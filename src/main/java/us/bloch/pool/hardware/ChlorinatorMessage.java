package us.bloch.pool.hardware;

import java.util.Arrays;

import static us.bloch.pool.hardware.PentairBusCodes.ChlorinatorOperation.*;

/**
 * A chlorinator message on the Pentair RS-485 bus, used by salt chlorine generators such as the
 * IntelliChlor and iChlor. Unlike {@link StandardMessage}, chlorinator messages use DLE/STX
 * ({@code 0x10 0x02}) and DLE/ETX ({@code 0x10 0x03}) framing with a single-byte checksum and no
 * protocol or source fields. Instances are obtained with the static factory {@link #newInstance}.
 */
public non-sealed class ChlorinatorMessage extends Message {
    /** DLE frame escape/start/end prefix byte ({@code 0x10}). */
    static final byte DLE = 0x10;

    /** STX start-of-frame byte ({@code 0x02}). */
    static final byte STX = 0x02;

    /** ETX end-of-frame byte ({@code 0x03}). */
    static final byte ETX = 0x03;

    /** Checksum contribution of the two-byte {@code 0x10 0x02} header ({@code 0x12}). */
    static final int HEADER_CHECKSUM = (DLE & 0xff) + (STX & 0xff);

    /**
     * Creates a chlorinator message with the specified contents. Note that the data array is
     * included in the message directly; it is not copied.
     *
     * @param dst the destination ID of this message (e.g., {@code 0x50} for chlorinator #1,
     *        {@code 0x00} for the controller)
     * @param cmd the command code of this message
     * @param data the data of this message
     * @throws NullPointerException if data is null
     */
    ChlorinatorMessage(byte dst, byte cmd, byte[] data) {
        super(dst, cmd, data);
    }

    /**
     * Creates a chlorinator message with the specified contents. Note that the data array is
     * included in the message directly; it is not copied. Different values of {@code cmd} yield
     * instances of different subclasses of {@code ChlorinatorMessage}.
     *
     * @param dst the destination ID of this message
     * @param cmd the command code of this message
     * @param data the data of this message
     * @return a chlorinator message with the specified contents
     * @throws NullPointerException if data is null
     */
    public static ChlorinatorMessage newInstance(byte dst, byte cmd, byte[] data) {
        return switch (cmd) {
            case CTL_REQ -> new ChlorinatorControlRequest(dst, cmd, data);
            case CTL_RSP -> new ChlorinatorControlResponse(dst, cmd, data);
            case MDL_RSP -> new ChlorinatorModelResponse(dst, cmd, data);
            case OUT_REQ -> new ChlorinatorOutputRequest(dst, cmd, data);
            case STS_RSP -> new ChlorinatorStatus(dst, cmd, data);
            case MDL_QRY -> new ChlorinatorModelQuery(dst, cmd, data);
            default      -> new ChlorinatorMessage(dst, cmd, data);
        };
    }

    @Override byte[] toWireBytes() {
        int checksum = HEADER_CHECKSUM + PentairBus.toInt(dst) + PentairBus.toInt(cmd);
        for (byte b : data)
            checksum += PentairBus.toInt(b);

        byte[] rawMsg = new byte[2 + 2 + data.length + 1 + 2];
        int cursor = 0;
        rawMsg[cursor++] = DLE;
        rawMsg[cursor++] = STX;
        rawMsg[cursor++] = dst;
        rawMsg[cursor++] = cmd;
        System.arraycopy(data, 0, rawMsg, cursor, data.length);
        cursor += data.length;
        rawMsg[cursor++] = (byte) checksum;
        rawMsg[cursor++] = DLE;
        rawMsg[cursor++] = ETX;

        assert cursor == rawMsg.length;
        return rawMsg;
    }

    /**
     * Returns a string representation for this chlorinator message, including all of the
     * underlying data. Subclasses override this method with one that interprets the data as
     * appropriate.
     */
    @Override public String toString() {
        return String.format("Chlorinator: Dst: %02x, Cmd: %02x, Data: %s",
                dst, cmd, PentairBus.toHexString(data));
    }

    /** Two chlorinator messages are equal if they contain the same bytes (dst, cmd, and data). */
    @Override public final boolean equals(Object o) {
        return (o instanceof ChlorinatorMessage msg) && dst == msg.dst
                && cmd == msg.cmd && Arrays.equals(data, msg.data);
    }

    /** Returns a hash code for this message (a digest of the underlying bytes). */
    @Override public final int hashCode() {
        int header = (dst & 0xff) | ((cmd & 0xff) << 8);
        return 31 * header + Arrays.hashCode(data);
    }
}
