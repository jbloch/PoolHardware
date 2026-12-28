/*
 * Copyright (c) 2016-2026 Joshua Bloch
 * SPDX-License-Identifier: MIT
 */

package us.bloch.pool.hardware;

import com.fazecast.jSerialComm.SerialPort;
import com.fazecast.jSerialComm.SerialPortInvalidPortException;

import java.io.BufferedInputStream;
import java.io.Closeable;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.time.LocalTime;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

import static java.util.stream.Collectors.joining;
import static java.util.stream.Collectors.toMap;
import static us.bloch.pool.hardware.PentairBusCodes.Station.isChlorinatorAddress;

/**
 * A programmatic interface to the Pentair swimming pool automation bus. This RS-485 bus is
 * shared by a controller (such as the SunTouch) and compatible devices such as the IntelliFlo
 * pump and the QuickTouch remote control transceiver. This class allows for packet monitoring
 * and injection on the bus, which in turn allows for monitoring and control of the connected
 * pool system (pool, pumps, lights, and so on).  The architecture of this class and its
 * associated message hierarchy is extensible, but it currently supports the devices that we have
 * in our pool system, and will likely need to be extended if it is to work for a more complex
 * system.
 *
 * <p>This class is thread-safe, subject to the limitations of the underlying hardware: Putting a
 * message on the bus with {@link #putMessage} does not guarantee that the message will be
 * received; messages can collide on the bus, causing them to be lost.
 *
 * @author Josh Bloch
 */
public class PentairBus implements Closeable {
    /** The Pentair bus baud rate is 9600. */
    private static final int BUS_BAUD_RATE = 9600;

    /** Maximum number of attempts for a single RPC before giving up. */
    private static final int MAX_RPC_ATTEMPTS = 5;

    /** Time to wait for a response on each RPC attempt before retrying, in nanoseconds. */
    private static final long RPC_ATTEMPT_TIMEOUT_NANOS = TimeUnit.MILLISECONDS.toNanos(500);

    /** Time without bus traffic before declaring the bus unreachable, in nanoseconds. */
    private static final long REACHABILITY_TIMEOUT_NANOS = TimeUnit.SECONDS.toNanos(10);

    /** The system port name or descriptor for the serial port used by this bus. */
    private final String portName;

    /** Serial port for the pool controller's RS-485 bus. */
    private final SerialPort busPort;

    /**
     * Input stream for pool controller's RS-485 bus. This is a BufferedInputStream wrapping
     * {@code busPort.getInputStream()}.
     */
    private final InputStream busIn;

    /** Output stream for pool controller's RS-485 bus. */
    private final OutputStream busOut;

    /** Daemon thread monitoring the bus for incoming messages. */
    private final Thread busMonitor;

    /** Whether this bus has been closed. */
    private final AtomicBoolean closed = new AtomicBoolean();

    /** The subscribers to the messages on this Pentair bus. */
    private final List<Subscription> subscriptions = new CopyOnWriteArrayList<>();

    /** Checksum of the standard message being read. Maintained by readStandardMessage, nextByte, and nextBytes. */
    private int checksum;

    /** Fair binary semaphore serializing RPCs so concurrent callers don't collide or steal replies. */
    private final Semaphore rpcPermit = new Semaphore(1, true);

    /**
     * Timestamp (from {@link System#nanoTime()}) of the most recent message received on the bus,
     * or of construction if no message has arrived yet.
     */
    private volatile long lastMessageTimeNanos = System.nanoTime();

    /**
     * Creates a {@code PentairBus} instance using the sole serial port present on the system.
     * This convenience constructor is intended for hosts with a single serial port; if zero or
     * multiple serial ports are detected, an {@link IOException} is thrown (listing the detected
     * ports when more than one is present).
     *
     * <p>Attempting to use multiple concurrent instances of this class atop the same serial
     * port, whether in a single process or multiple processes, is not supported.
     *
     * @throws IOException if the system does not have exactly one serial port, or if the port
     *         cannot be opened or configured
     */
    public PentairBus() throws IOException {
        this(soleSerialPortName());
    }

    /** Returns the system port name of the sole serial port, or throws IOException if count != 1. */
    private static String soleSerialPortName() throws IOException {
        SerialPort[] ports = SerialPort.getCommPorts();
        if (ports.length == 1)
            return ports[0].getSystemPortName();
        if (ports.length == 0)
            throw new IOException("No serial ports found.");
        String available = Arrays.stream(ports)
                .map(p -> p.getSystemPortName() + " (" + p.getDescriptivePortName() + ")")
                .collect(joining(", "));
        throw new IOException("Expected a single serial port, but found " + ports.length + ": " + available);
    }

    /**
     * Creates a PentairBus instance for the serial port with the given name (for example,
     * {@code "/dev/ttyUSB0"} on Linux, {@code "/dev/cu.usbserial-..."} on macOS, or
     * {@code "COM3"} on Windows). This constructor starts a single daemon thread to monitor the
     * communication bus for traffic and parse the traffic into messages. This is the only thread
     * that reads from the serial port.
     *
     * <p>Attempting to use multiple concurrent instances of this class atop the same serial
     * port, whether in a single process or multiple processes, is not supported.
     *
     * @param portName the system port name or descriptor for the serial port
     * @throws NullPointerException if {@code portName} is null
     * @throws IOException if the named serial port cannot be opened or configured
     */
    public PentairBus(String portName) throws IOException {
        this.portName = Objects.requireNonNull(portName, "Port name must not be null.");
        try {
            busPort = SerialPort.getCommPort(portName);
        } catch (SerialPortInvalidPortException e) {
            throw new IOException("Invalid serial port: " + portName, e);
        }

        busPort.setComPortParameters(BUS_BAUD_RATE, 8, SerialPort.ONE_STOP_BIT, SerialPort.NO_PARITY);
        busPort.setFlowControl(SerialPort.FLOW_CONTROL_DISABLED);
        busPort.setComPortTimeouts(
                SerialPort.TIMEOUT_READ_SEMI_BLOCKING | SerialPort.TIMEOUT_WRITE_BLOCKING, 0, 0);
        if (!busPort.openPort())
            throw new IOException("Unable to open serial port: " + portName);

        busIn = new BufferedInputStream(busPort.getInputStream());
        busOut = busPort.getOutputStream();
        busMonitor = new Thread(() -> {
            while (!closed.get()) {
                try {
                    Message msg = getMessageFromBus();
                    lastMessageTimeNanos = System.nanoTime();

                    // Deliver message to all subscribers
                    for (Subscription subscription : subscriptions)
                        subscription.messageQueue.add(msg);
                } catch (IOException e) {
                    if (!closed.get())
                        System.err.println("IO error when attempting to read message from bus: " + e);
                } catch (RuntimeException e) {
                    if (!closed.get())
                        System.err.println("Unexpected error when reading message from bus: " + e);
                }
            }
        }, "us.bloch.pool.PentairBus RS-485 bus monitor (serial port " + portName + ")");
        busMonitor.setDaemon(true);
        busMonitor.start();
    }

    /** {@return the system port name or descriptor for the serial port used by this bus} */
    public String portName() {
        return portName;
    }

    /**
     * Closes this {@code PentairBus}, releasing the underlying serial port and stopping the
     * background bus monitor thread. Calling this method on an already closed bus has no effect.
     *
     * @throws IOException if an I/O error occurs while closing the serial port
     */
    @Override public void close() throws IOException {
        if (!closed.compareAndSet(false, true))
            return;

        subscriptions.clear();
        busMonitor.interrupt();
        try (busIn; busOut) {
            // Close the underlying port first to unblock busMonitor, then close the stream wrappers.
            if (busPort.isOpen() && !busPort.closePort())
                throw new IOException("Unable to close serial port: " + busPort.getSystemPortName());
        }
    }

    /**
     * Subscribes to the bus and returns a subscription, which encapsulates a blocking queue to
     * which all messages on the bus will be delivered as they become available. Messages will be
     * delivered to the queue until the subscription is closed. Messages sent by this {@code
     * PentairBus} instance (via {@link #putMessage(Message)}) will <em>not</em> be delivered as
     * part of the subscription.
     *
     * @return a new subscription to messages on this bus
     * @throws IllegalStateException if this bus has been closed
     */
    public Subscription subscribe() {
        if (closed.get())
            throw new IllegalStateException("Pentair bus is closed");
        return new Subscription();
    }

    /**
     * Puts the given request message on the bus, and waits for a response of the expected type.
     * Retries up to {@value #MAX_RPC_ATTEMPTS} times if no matching response arrives within the
     * per-attempt timeout (which can happen if there is bus contention). Note that this retry
     * policy assumes the request is idempotent, which is true for all known request messages.
     * Fails immediately if the bus is currently unreachable or closed.
     *
     * @param request the request message
     * @param <T> the response type
     * @param <R> the request message type
     * @return the response message
     * @throws NullPointerException if {@code request} is null
     * @throws InterruptedException if the calling thread is interrupted while waiting
     * @throws IOException if the bus is closed or unreachable, writing fails, or no response arrives
     */
    public <T extends Message, R extends Message & RequestMessage<T>> T rpc(R request)
            throws IOException, InterruptedException {
        Objects.requireNonNull(request, "Request must not be null.");
        Class<T> responseType = request.responseType();

        if (closed.get())
            throw new IOException("Pentair bus is closed");
        if (!isReachable())
            throw new IOException("Pentair bus is unreachable");

        rpcPermit.acquire();
        try (Subscription sub = subscribe()) {
            for (int attempt = 0; attempt < MAX_RPC_ATTEMPTS; attempt++) {
                if (closed.get())
                    throw new IOException("Pentair bus is closed");
                if (!isReachable())
                    throw new IOException("Pentair bus is unreachable");

                putMessage(request);

                long deadline = System.nanoTime() + RPC_ATTEMPT_TIMEOUT_NANOS;
                while (true) {
                    long remaining = deadline - System.nanoTime();
                    if (remaining <= 0)
                        break;

                    Message msg = sub.queue().poll(remaining, TimeUnit.NANOSECONDS);
                    if (msg == null)
                        break;

                    if (responseType.isInstance(msg) && request.matchesResponse(msg))
                        return responseType.cast(msg);
                }
            }
            if (closed.get())
                throw new IOException("Pentair bus is closed");
            throw new IOException("No response after " + MAX_RPC_ATTEMPTS + " attempts: " + request);
        } catch (IllegalStateException e) {
            if (closed.get())
                throw new IOException("Pentair bus is closed", e);
            throw e;
        } finally {
            rpcPermit.release();
        }
    }

    /** Returns true if a message has been observed on the bus within the reachability timeout. */
    private boolean isReachable() {
        return System.nanoTime() - lastMessageTimeNanos < REACHABILITY_TIMEOUT_NANOS;
    }

    /** The two framing formats carried on the Pentair RS-485 bus. */
    private enum FrameFormat { STANDARD, CHLORINATOR }

    /** Gets a message from the RS-485 bus, waiting if necessary. */
    private Message getMessageFromBus() throws IOException {
        while (true) {
            Message msg = switch (getHeader()) {
                case STANDARD    -> readStandardMessage();
                case CHLORINATOR -> readChlorinatorMessage();
            };
            if (msg != null)
                return msg;
        }
    }

    /**
     * Reads the body, checksum, and constructs a {@link StandardMessage} after its
     * {@code 0x00 0xFF 0xA5} header has been consumed. Returns {@code null} if the frame is
     * malformed or fails checksum verification.
     */
    private StandardMessage readStandardMessage() throws IOException {
        checksum = HEADER_CHECKSUM;

        byte ver = nextByte();
        byte dst = nextByte();
        byte src = nextByte();
        byte cmd = nextByte();

        int dataLen = toInt(nextByte());
        if (dataLen >= 30) {
            System.err.printf(
                    "%s: Pentair message data length too high: %d, abandoning message%n",
                    LocalTime.now(), dataLen);
            System.err.printf(">> Ver: %02x, Dst: %02x, Src: %02x, Cmd: %02x, DataLen: %02x%n",
                    ver, dst, src, cmd, dataLen);
            return null;
        }
        byte[] data = nextBytes(dataLen);

        int actualChecksum = checksum;
        int expectedChecksum = toInt(nextByte(), nextByte());
        if (actualChecksum != expectedChecksum) {
            System.err.printf(
                  "%s: Checksum error reading message from Pentair bus. Expecting %d, got %d%n",
                  LocalTime.now(), expectedChecksum, actualChecksum);
            System.err.printf(">> Ver: %02x, Dst: %02x, Src: %02x, Cmd: %02x, Data: %s%n",
                              ver, dst, src, cmd, toHexString(data));
            return null;
        }

        try {
            return StandardMessage.newInstance(ver, dst, src, cmd, data);
        } catch (RuntimeException e) {
            System.err.printf("%s: Error parsing message from Pentair bus: %s%n",
                    LocalTime.now(), e);
            System.err.printf(">> Ver: %02x, Dst: %02x, Src: %02x, Cmd: %02x, Data: %s%n",
                    ver, dst, src, cmd, toHexString(data));
            return null;
        }
    }

    /** Maximum body length (dst + cmd + data + checksum + trailer prefix) accepted for a chlorinator frame. */
    private static final int MAX_CHLORINATOR_BODY_LEN = 64;

    /**
     * Reads the body, checksum, and {@code 0x10 0x03} trailer of a {@link Chlorinator.Message}
     * after its {@code 0x10 0x02} header has been consumed. Returns {@code null} if the frame is
     * malformed or fails checksum verification.
     */
    private Chlorinator.Message readChlorinatorMessage() throws IOException {
        byte dst = nextByte();
        if (!isChlorinatorAddress(dst))
            return null;

        byte[] buf = new byte[MAX_CHLORINATOR_BODY_LEN];
        buf[0] = dst;
        int len = 1;
        boolean seenDle = false;

        while (true) {
            byte b = nextByte();
            if (seenDle && b == Chlorinator.Message.ETX) {
                // Previous byte (DLE) is part of the DLE/ETX trailer, not the body
                len--;
                break;
            }
            if (len >= buf.length) {
                System.err.printf(
                        "%s: Chlorinator message too long (> %d bytes), abandoning message%n",
                        LocalTime.now(), buf.length);
                return null;
            }
            buf[len++] = b;
            seenDle = (b == Chlorinator.Message.DLE);
        }

        // Minimum valid body: dst (1) + cmd (1) + checksum (1)
        if (len < 3) {
            System.err.printf(
                    "%s: Chlorinator message too short (%d bytes), abandoning message%n",
                    LocalTime.now(), len);
            return null;
        }

        int expectedChecksum = toInt(buf[len - 1]);
        int actualChecksum = Chlorinator.Message.HEADER_CHECKSUM;
        for (int i = 0; i < len - 1; i++)
            actualChecksum += toInt(buf[i]);
        actualChecksum &= 0xff;

        byte cmd = buf[1];
        byte[] data = Arrays.copyOfRange(buf, 2, len - 1);

        if (actualChecksum != expectedChecksum) {
            System.err.printf(
                    "%s: Checksum error reading chlorinator message. Expecting %d, got %d%n",
                    LocalTime.now(), expectedChecksum, actualChecksum);
            System.err.printf(">> Chlorinator Dst: %02x, Cmd: %02x, Data: %s%n",
                    dst, cmd, toHexString(data));
            return null;
        }

        try {
            return Chlorinator.Message.newInstance(dst, cmd, data);
        } catch (RuntimeException e) {
            System.err.printf("%s: Error parsing chlorinator message from Pentair bus: %s%n",
                    LocalTime.now(), e);
            System.err.printf(">> Chlorinator Dst: %02x, Cmd: %02x, Data: %s%n",
                    dst, cmd, toHexString(data));
            return null;
        }
    }

    /**
     * Returns the next byte from the RS-485 bus, waiting if necessary, and updates checksum.
     *
     * @throws IOException if an error is encountered attempting to read a byte from the bus
     */
    private byte nextByte() throws IOException {
        int result = busIn.read();
        if (result < 0) {
            throw new IOException("EOF on serial port");
        } else {
            checksum += result;
            return (byte) result;
        }
    }

    /**
     * Returns the specified number of bytes from the RS-485 bus and updates checksum.  This
     * method assumes that the specified number of bytes are already available on the serial port
     * (without blocking).
     *
     * @throws IOException the specified number of bytes weren't available
     */
    private byte[] nextBytes(int numBytes) throws IOException {
        byte[] result = new byte[numBytes];

        int justGot;
        for(int got = 0; got != numBytes; got += justGot) {
            justGot = busIn.read(result, got, numBytes - got);
            if (justGot == -1 || justGot == 0) {
                throw new IOException(
                        String.format("EOF on serial port after %d bytes, expecting %d",
                                      got, numBytes));
            }
        }

        for (byte b : result)
            checksum += toInt(b);

        return result;
    }

    /** The three-byte header that we look for when receiving standard messages from the bus. */
    private static final byte[] RCV_HEADER = new byte[]{ 0x00, (byte) 0xff, (byte) 0xa5 };

    /** The checksum value for the standard header. (Checksum computation starts at final byte of header.) */
    private static final int HEADER_CHECKSUM = 0xa5;

    /**
     * Consumes bytes from the bus until either a standard header ({@code 0x00 0xFF 0xA5}) or a
     * chlorinator header ({@code 0x10 0x02}) is seen, returning the corresponding frame format.
     */
    private FrameFormat getHeader() throws IOException {
        int stdIdx = 0;
        boolean seenDle = false;
        while (true) {
            byte b = nextByte();
            if (seenDle && b == Chlorinator.Message.STX)
                return FrameFormat.CHLORINATOR;
            seenDle = (b == Chlorinator.Message.DLE);

            if (b == RCV_HEADER[stdIdx]) {
                if (++stdIdx == RCV_HEADER.length)
                    return FrameFormat.STANDARD;
            } else {
                stdIdx = (b == RCV_HEADER[0]) ? 1 : 0;
            }
        }
    }

    /**
     * Puts the specified message on the Pentair bus.
     *
     * @param msg the message to send
     * @throws NullPointerException if {@code msg} is null
     * @throws IOException if this bus is closed or an error occurs while attempting to write
     *         message to serial port
     */
    public synchronized void putMessage(Message msg) throws IOException {
        Objects.requireNonNull(msg, "Message must not be null.");
        if (closed.get())
            throw new IOException("Pentair bus is closed");

        busOut.write(msg.toWireBytes());
    }

    // Enum types representing information contained in messages, and associated methods & constants

    /** A physical or virtual circuit managed by the pool controller. */
    public enum Circuit {
        /** The pool circulation circuit. */
        POOL((byte) 0x06),

        /** The spa circulation circuit. */
        SPA((byte) 0x01),

        /** Auxiliary relay circuit 1. */
        AUX1((byte) 0x02),

        /** Auxiliary relay circuit 2. */
        AUX2((byte) 0x03),

        /** Auxiliary relay circuit 3. */
        AUX3((byte) 0x04),

        /** Virtual feature circuit 1. */
        FEATURE1((byte) 0x05),

        /** Virtual feature circuit 2. */
        FEATURE2((byte) 0x07),

        /** Virtual feature circuit 3. */
        FEATURE3((byte) 0x08),

        /** Virtual feature circuit 4. */
        FEATURE4((byte) 0x09),

        /** Heat boost circuit (temporarily raises the active body's setpoint). */
        HEAT_BOOST((byte) 0x85),

        /** Master heat enable circuit. */
        HEAT_ENABLE((byte) 0x86);

        /** A de facto constant representing all of the auxiliary circuits. */
        static final Set<Circuit> AUX_CIRCUITS = EnumSet.of(Circuit.AUX1, Circuit.AUX2, Circuit.AUX3);

        /** A de facto constant representing all of the feature circuits. */
        static final Set<Circuit> FEATURE_CIRCUITS =
                EnumSet.of(Circuit.FEATURE1, Circuit.FEATURE2,Circuit.FEATURE3, Circuit.FEATURE4);

        /** The number used by the controller to represent this circuit. */
        private final byte number;

        Circuit(byte number) {
            this.number = number;
        }

        /** {@return the byte code used by the controller to represent this circuit} */
        public byte code() {
            return number;
        }

        /** A map from code to circuit. */
        private static final Map<Byte, Circuit> codeToCircuit
                = Arrays.stream(values()).collect(toMap(Circuit::code, circuit -> circuit));

        /**
         * {@return the circuit with the specified code, or {@code null} if the code is invalid}
         *
         * @param code the Pentair circuit code
         */
        public static Circuit forCode(byte code) {
            return codeToCircuit.get(code);
        }
    }

    /** Returns the circuits represented by the given bytes from the status message. */
    static Set<Circuit> circuits(int byte2, int byte3) {
        Set<Circuit> result = EnumSet.noneOf(Circuit.class);
        if ((byte2 & 0x20) != 0)
            result.add(Circuit.POOL);
        if ((byte2 & 1) != 0)
            result.add(Circuit.SPA);
        if ((byte2 & 2) != 0)
            result.add(Circuit.AUX1);
        if ((byte2 & 4) != 0)
            result.add(Circuit.AUX2);
        if ((byte2 & 8) != 0)
            result.add(Circuit.AUX3);
        if ((byte2 & 0x10) != 0)
            result.add(Circuit.FEATURE1);
        if ((byte2 & 0x40) != 0)
            result.add(Circuit.FEATURE2);
        if ((byte2 & 0x80) != 0)
            result.add(Circuit.FEATURE3);
        if ((byte3 & 0x01) != 0)
            result.add(Circuit.FEATURE4);
        return result;
    }

    /** The state of a powered circuit, either on or off. */
    public enum CircuitPowerState {
        /** The circuit is switched on. */
        ON((byte)  0b1),

        /** The circuit is switched off. */
        OFF((byte) 0b0);

        private final byte code;

        CircuitPowerState(byte code) {
            this.code = code;
        }

        /**
         * {@return the Pentair byte code for this circuit power state} (As you'd expect, OFF is 0,
         * ON is 1.)
         */
        public byte code() {
            return code;
        }

        /** Returns the circuit power state for the specified Pentair code. */
        static CircuitPowerState forCode(byte code) {
            if (code != 0 && code != 1) {
                throw new IllegalArgumentException(String.format("Illegal circuit state code: %x", code));
            } else {
                return code == 0 ? OFF : ON;
            }
        }
    }


    /**
     * A heat source (or {@link HeatSource#UNHEATED}, which represents the absence of a heat
     * source).
     */
    public enum HeatSource {
        /** No heat. */
        UNHEATED(0),

        /** The gas (or electric) heater. */
        HEATER(1),

        /** The solar heater if solar temperature is high enough, otherwise gas (or electric). */
        SOLAR_PREF(2),

        /** The solar heater, or no heat if the solar temperature is not high enough. */
        SOLAR(3);

        private final int code;

        HeatSource(int code) {
            this.code = code;
        }

        /**
         * Returns the heat source corresponding to the specified code (which occupies the two
         * low-order bits of the given int).
         */
        static HeatSource poolSourceFromCode(int heatSourceCode) {
            return switch (heatSourceCode & 0b11) {
                case 0 -> UNHEATED;
                case 1 -> HEATER;
                case 2 -> SOLAR_PREF;
                case 3 -> SOLAR;
                default -> throw new AssertionError("Bad heat source code: " + heatSourceCode);
            };
        }

        /**
         * Returns the spa heat source indicated by the combined code in the four low-order bits of
         * the given int.
         */
        static HeatSource spaSourceFromCode(int heatSourceCode) {
            return poolSourceFromCode(heatSourceCode >> 2);
        }

        /** Returns the combined heat source code for the specified heat sources. */
        static byte codeFromSources(HeatSource poolSource, HeatSource spaSource) {
            return (byte) (poolSource.code | (spaSource.code << 2));
        }
    }

    /** A subscription to Pentair bus messages (furnished by {@link PentairBus#subscribe()}). */
    public class Subscription implements AutoCloseable {
        final BlockingQueue<Message> messageQueue = new LinkedBlockingQueue<>();

        /**
         * Creating new subscription enters it onto the list of outstanding subscriptions, enabling
         * message delivery.
         */
        Subscription() {
            subscriptions.add(this);
            if (closed.get()) {
                subscriptions.remove(this);
                throw new IllegalStateException("Pentair bus is closed");
            }
        }

        /** {@return the queue associated with this subscription} */
        public BlockingQueue<Message> queue() {
            return messageQueue;
        }

        /**
         * Terminates this subscription, ensuring that no more messages are enqueued on its queue.
         * Failing to terminate a subscription when it is no longer needed wastes computation and
         * memory.
         */
        public void close() {
            subscriptions.remove(this);
        }
    }

    // ***Utility Functions***

    /** The ith element of this array is the Unicode character for the hex digit i. */
    private static final char[] HEX_CHARS = "0123456789abcdef".toCharArray();

    /** Translates a byte array into a string of space-separated pairs of hex digits. */
    static String toHexString(byte[] bytes) {
        if (bytes.length == 0) {
            return "";
        } else {
            StringBuilder result = new StringBuilder(3 * bytes.length);

            for (byte b : bytes) {
                result.append(HEX_CHARS[b >> 4 & 0xf]);
                result.append(HEX_CHARS[b & 0xf]);
                result.append(' ');
            }

            result.setLength(result.length() - 1);  // Remove trailing space
            return result.toString();
        }
    }

    /* Returns int with the same value as the given unsigned byte (suppresses sign extension). */
    static int toInt(byte b) {
        return b & 0xff;
    }

    /** Returns the int value described by the two specified bytes. */
    static int toInt(byte high, byte low) {
        return 0x100 * toInt(high) + toInt(low);
    }
}
