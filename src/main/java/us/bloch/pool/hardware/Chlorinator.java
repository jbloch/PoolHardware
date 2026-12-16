/*
 * Copyright (c) 2016-2026 Joshua Bloch
 * SPDX-License-Identifier: MIT
 */

package us.bloch.pool.hardware;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;

import static us.bloch.pool.hardware.PentairBusCodes.ChlorinatorOperation.*;
import static us.bloch.pool.hardware.PentairBusCodes.Operation.*;
import static us.bloch.pool.hardware.PentairBusCodes.Protocol.CP;
import static us.bloch.pool.hardware.PentairBusCodes.Station.*;

/**
 * Message types and supporting enums for controlling a chlorinator (e.g., IntelliChlor).
 */
public class Chlorinator {
    private Chlorinator() {}

    /**
     * An alert or fault condition reported by a Pentair salt chlorine generator (IntelliChlor /
     * iChlor) in bits 0–6 of its status byte. (Bit 7, {@code 0x80}, is normally set by the cell
     * during healthy operation and is ignored.)
     */
    public enum Alert {
        /** Insufficient water flow across the cell's flow switch. */
        LOW_FLOW(0x01),

        /** Salt concentration is low. */
        LOW_SALT(0x02),

        /** Salt concentration is very low (chlorination shut off). */
        VERY_LOW_SALT(0x04),

        /** Cell is drawing abnormally high current. */
        HIGH_CURRENT(0x08),

        /** Cell blades require cleaning or inspection. */
        CLEAN_CELL(0x10),

        /** Supply voltage to the cell is low. */
        LOW_VOLTAGE(0x20),

        /** Water temperature is below the cell's cold-water cutoff. */
        WATER_TEMP_LOW(0x40);

        final int mask;

        Alert(int mask) {
            this.mask = mask;
        }

        /**
         * Returns an unmodifiable set of alerts corresponding to bits 0–6 of the given status byte.
         * An empty set indicates normal operation with no active alerts.
         */
        static Set<Alert> fromStatusByte(byte statusByte) {
            int bits = statusByte & 0x7f;
            if (bits == 0)
                return Collections.emptySet();
            EnumSet<Alert> alerts = EnumSet.noneOf(Alert.class);
            for (Alert alert : values()) {
                if ((bits & alert.mask) != 0)
                    alerts.add(alert);
            }
            return Collections.unmodifiableSet(alerts);
        }
    }

    /**
     * Request sent to the pool controller to change the IntelliChlor pool/spa output setpoints and
     * optional super-chlorination duration. Elicits a {@link StateChangeResponse}.
     */
    public static class ConfigurationChangeRequest extends StandardMessage
            implements RequestMessage<StateChangeResponse> {
        /** Maximum super-chlorination duration supported by Pentair controllers, in hours. */
        public static final int MAX_SUPER_CHLOR_HOURS = 24;

        /** Whether the chlorinator is enabled in the pool controller. */
        public final boolean enabled;

        /** Desired pool sanitizer output setpoint, in percent ({@code 0–100}). */
        public final int poolSetpoint;

        /** Desired spa sanitizer output setpoint, in percent ({@code 0–100}). */
        public final int spaSetpoint;

        /** Desired super-chlorination duration in hours ({@code 0} to disable). */
        public final int superChlorHours;

        ConfigurationChangeRequest(byte ver, byte dst, byte src, byte cmd, byte[] data) {
            super(ver, dst, src, cmd, data);
            assert cmd == CCC;
            if (data.length < 3)
                throw new IllegalArgumentException("Expected at least 3 data bytes, got " + data.length);

            int b0 = PentairBus.toInt(data[0]);
            this.enabled = (b0 & 0x01) != 0;
            this.spaSetpoint = b0 >>> 1;
            this.poolSetpoint = PentairBus.toInt(data[1]);
            int b2 = PentairBus.toInt(data[2]);
            this.superChlorHours = (b2 & 0x80) != 0 ? (b2 & 0x7f) : 0;
        }

        /**
         * Creates a request to configure the pool and spa chlorinator output setpoints (with
         * super-chlorination off).
         *
         * @param poolSetpoint desired pool output percentage, in {@code [0, 100]}
         * @param spaSetpoint desired spa output percentage, in {@code [0, 100]}
         * @throws IllegalArgumentException if either setpoint is outside {@code [0, 100]}
         */
        public ConfigurationChangeRequest(int poolSetpoint, int spaSetpoint) {
            this(poolSetpoint, spaSetpoint, 0);
        }

        /**
         * Creates a request to configure the pool and spa chlorinator output setpoints and
         * super-chlorination duration.
         *
         * @param poolSetpoint desired pool output percentage, in {@code [0, 100]}
         * @param spaSetpoint desired spa output percentage, in {@code [0, 100]}
         * @param superChlorHours desired super-chlorination duration in hours, in
         *        {@code [0, 24]} ({@code 0} disables super-chlorination)
         * @throws IllegalArgumentException if either setpoint is outside {@code [0, 100]}, or if
         *         {@code superChlorHours} is outside {@code [0, 24]}
         */
        public ConfigurationChangeRequest(int poolSetpoint, int spaSetpoint, int superChlorHours) {
            this(CP, CTL, RSL, CCC, encodePayload(poolSetpoint, spaSetpoint, superChlorHours));
        }

        private static byte[] encodePayload(int poolSetpoint, int spaSetpoint, int superChlorHours) {
            if (poolSetpoint < 0 || poolSetpoint > 100 || spaSetpoint < 0 || spaSetpoint > 100)
                throw new IllegalArgumentException(
                        "Chlorinator setpoint(s) out of range: " + poolSetpoint + ", " + spaSetpoint);
            if (superChlorHours < 0 || superChlorHours > MAX_SUPER_CHLOR_HOURS)
                throw new IllegalArgumentException(
                        "Super-chlorination hours out of range: " + superChlorHours);

            byte b0 = (byte) ((spaSetpoint << 1) | 0x01); // Bit 0 = 1 keeps IntelliChlor enabled
            byte b1 = (byte) poolSetpoint;
            byte b2 = (byte) (superChlorHours > 0 ? (superChlorHours | 0x80) : 0);
            return new byte[] { b0, b1, b2, 0, 0, 0, 0, 0, 0, 0 };
        }

        @Override public Class<StateChangeResponse> responseType() {
            return StateChangeResponse.class;
        }

        /** Returns a string representation of this message. */
        @Override public String toString() {
            return enabled
                    ? String.format("Chlorinator configuration change request: Pool: %d%%, Spa: %d%%, Super-chlor: %dh",
                            poolSetpoint, spaSetpoint, superChlorHours)
                    : "Chlorinator configuration change request: DISABLED";
        }
    }

    /**
     * Request sent to the pool controller to query its IntelliChlor configuration and status.
     * Elicits a {@link Status} message from the controller.
     */
    public static class StatusQuery extends StandardMessage
            implements RequestMessage<Status> {
        /** An instance of this message that can be placed on the bus to query chlorinator status. */
        public static final StatusQuery INSTANCE
                = new StatusQuery(CP, CTL, RSL, CCQ, new byte[] { 0x00 });

        StatusQuery(byte ver, byte dst, byte src, byte cmd, byte[] data) {
            super(ver, dst, src, cmd, data);
            assert cmd == CCQ;
        }

        @Override public Class<Status> responseType() {
            return Status.class;
        }

        /** Returns a string representation of this message. */
        @Override public String toString() {
            return "Chlorinator status request.";
        }
    }

    /**
     * Chlorinator configuration and status message issued by the pool controller in response to a
     * {@link StatusQuery} message.
     */
    public static class Status extends StandardMessage {
        /** Whether the chlorinator is enabled in the pool controller. */
        public final boolean enabled;

        /** Pool sanitizer output setpoint, in percent ({@code 0–100}). */
        public final int poolSetpoint;

        /** Spa sanitizer output setpoint, in percent ({@code 0–100}). */
        public final int spaSetpoint;

        /** Salt concentration in parts per million (reported in increments of 50 ppm). */
        public final int saltPpm;

        /** Unmodifiable set of active chlorinator alerts; empty if operating normally. */
        public final Set<Alert> alerts;

        /** Remaining super-chlorination duration in hours ({@code 0} if not super-chlorinating). */
        public final int superChlorHours;

        /** Model name reported by the chlorinator (e.g., {@code "Intellichlor--60"}). */
        public final String model;

        Status(byte ver, byte dst, byte src, byte cmd, byte[] data) {
            super(ver, dst, src, cmd, data);
            assert cmd == CCS;
            if (data.length < 6)
                throw new IllegalArgumentException("Expected at least 6 data bytes, got " + data.length);

            int b0 = PentairBus.toInt(data[0]);
            this.enabled = (b0 & 0x01) != 0;
            this.spaSetpoint = b0 >>> 1;
            this.poolSetpoint = PentairBus.toInt(data[1]);
            this.saltPpm = PentairBus.toInt(data[3]) * 50;
            this.alerts = Alert.fromStatusByte(data[4]);
            this.superChlorHours = PentairBus.toInt(data[5]);
            this.model = data.length > 6
                    ? new String(data, 6, data.length - 6, StandardCharsets.US_ASCII)
                            .replace("\0", "").trim()
                    : "";
        }

        /** Returns a string representation of this message. */
        @Override public String toString() {
            String statusStr = alerts.isEmpty() ? "OK" : alerts.toString();
            String modelStr = model.isEmpty() ? "" : ", Model: " + model;
            return String.format(
                    "Enabled: %s, Pool: %d%%, Spa: %d%%, Salt: %d ppm, Status: %s, Super-chlor: %dh%s",
                    enabled, poolSetpoint, spaSetpoint, saltPpm, statusStr, superChlorHours, modelStr);
        }
    }

    /**
     * Periodic control/keepalive poll sent from the pool controller to the chlorinator, keeping the
     * cell under external controller management. Elicits a {@link ControlResponse}.
     */
    public static class ControlRequest extends Message
            implements RequestMessage<ControlResponse> {
        /** An instance of this message targeting chlorinator #1. */
        public static final ControlRequest INSTANCE
                = new ControlRequest(CHL, CCRQ, new byte[] { 0x00 });

        ControlRequest(byte dst, byte cmd, byte[] data) {
            super(dst, cmd, data);
            assert cmd == CCRQ;
        }

        @Override public Class<ControlResponse> responseType() {
            return ControlResponse.class;
        }

        /** Returns a string representation of this message. */
        @Override public String toString() {
            return "Chlorinator control poll.";
        }
    }

    /**
     * Acknowledgment sent by the chlorinator in response to a {@link ControlRequest}.
     */
    public static class ControlResponse extends Message {
        ControlResponse(byte dst, byte cmd, byte[] data) {
            super(dst, cmd, data);
            assert cmd == CCRS;
        }

        /** Returns a string representation of this message. */
        @Override public String toString() {
            return "Chlorinator control ack.";
        }
    }

    /**
     * A chlorinator message on the Pentair RS-485 bus, used by salt chlorine generators such as the
     * IntelliChlor and iChlor. Unlike {@link StandardMessage}, chlorinator messages use DLE/STX
     * ({@code 0x10 0x02}) and DLE/ETX ({@code 0x10 0x03}) framing with a single-byte checksum and no
     * protocol or source fields. Instances are obtained with the static factory {@link #newInstance}.
     */
    public non-sealed static class Message extends us.bloch.pool.hardware.Message {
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
        Message(byte dst, byte cmd, byte[] data) {
            super(dst, cmd, data);
        }

        /**
         * Creates a chlorinator message with the specified contents. Note that the data array is
         * included in the message directly; it is not copied. Different values of {@code cmd} yield
         * instances of different subclasses of {@code Chlorinator.Message}.
         *
         * @param dst the destination ID of this message
         * @param cmd the command code of this message
         * @param data the data of this message
         * @return a chlorinator message with the specified contents
         * @throws NullPointerException if data is null
         */
        public static Message newInstance(byte dst, byte cmd, byte[] data) {
            return switch (cmd) {
                case CCRQ -> new ControlRequest(dst, cmd, data);
                case CCRS -> new ControlResponse(dst, cmd, data);
                case CMRS -> new ModelResponse(dst, cmd, data);
                case CORQ -> new OutputChangeRequest(dst, cmd, data);
                case CORS -> new OutputChangeResponse(dst, cmd, data);
                case CMQY -> new ModelQuery(dst, cmd, data);
                default   -> new Message(dst, cmd, data);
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
            return (o instanceof Message msg) && dst == msg.dst
                    && cmd == msg.cmd && Arrays.equals(data, msg.data);
        }

        /** Returns a hash code for this message (a digest of the underlying bytes). */
        @Override public final int hashCode() {
            int header = (dst & 0xff) | ((cmd & 0xff) << 8);
            return 31 * header + Arrays.hashCode(data);
        }
    }

    /**
     * Query sent from the pool controller to the chlorinator requesting its version and model name.
     * Elicits a {@link ModelResponse}.
     */
    public static class ModelQuery extends Message
            implements RequestMessage<ModelResponse> {
        /** An instance of this message targeting chlorinator #1. */
        public static final ModelQuery INSTANCE
                = new ModelQuery(CHL, CMQY, new byte[] { 0x00 });

        ModelQuery(byte dst, byte cmd, byte[] data) {
            super(dst, cmd, data);
            assert cmd == CMQY;
        }

        @Override public Class<ModelResponse> responseType() {
            return ModelResponse.class;
        }

        /** Returns a string representation of this message. */
        @Override public String toString() {
            return "Chlorinator model query.";
        }
    }

    /**
     * Response sent by the chlorinator to a {@link ModelQuery}, reporting its version byte
     * and ASCII model string (for example, {@code "Intellichlor--60"}).
     */
    public static class ModelResponse extends Message {
        /** Version byte reported by the chlorinator. */
        public final int version;

        /** Model name reported by the chlorinator (e.g., {@code "Intellichlor--60"}). */
        public final String model;

        ModelResponse(byte dst, byte cmd, byte[] data) {
            super(dst, cmd, data);
            assert cmd == CMRS;
            if (data.length < 2)
                throw new IllegalArgumentException("Expected at least 2 data bytes, got " + data.length);

            this.version = PentairBus.toInt(data[0]);
            this.model = new String(data, 1, data.length - 1, StandardCharsets.US_ASCII)
                    .replace("\0", "").trim();
        }

        /** Returns a string representation of this message. */
        @Override public String toString() {
            return String.format("Model: %s (ver %d)", model, version);
        }
    }

    /**
     * Command sent from the pool controller to the chlorinator specifying the desired sanitizer output
     * percentage ({@code 0–100}), or {@link #BOOST} ({@code 101}) for super-chlorination. Elicits a
     * {@link OutputChangeResponse} response.
     */
    public static class OutputChangeRequest extends Message
            implements RequestMessage<OutputChangeResponse> {
        /** Special output value requesting super-chlorination (boost) mode ({@code 101}). */
        public static final int BOOST = 101;

        /** Requested output percentage in {@code [0, 100]}, or {@link #BOOST} ({@code 101}). */
        public final int outputPercent;

        OutputChangeRequest(byte dst, byte cmd, byte[] data) {
            super(dst, cmd, data);
            assert cmd == CORQ;
            if (data.length < 1)
                throw new IllegalArgumentException("Expected at least 1 data byte, got " + data.length);

            this.outputPercent = PentairBus.toInt(data[0]);
        }

        /**
         * Creates an output request targeting chlorinator #1 with the specified output percentage.
         *
         * @param outputPercent desired output percentage in {@code [0, 100]}, or {@link #BOOST}
         *        ({@code 101}) for super-chlorination
         * @throws IllegalArgumentException if {@code outputPercent} is negative or greater than
         *         {@link #BOOST}
         */
        public OutputChangeRequest(int outputPercent) {
            this(CHL, CORQ, encodePayload(outputPercent));
        }

        private static byte[] encodePayload(int outputPercent) {
            if (outputPercent < 0 || outputPercent > BOOST)
                throw new IllegalArgumentException(
                        "Chlorinator output percent out of range: " + outputPercent);
            return new byte[] { (byte) outputPercent };
        }

        /** {@return {@code true} if this request commands super-chlorination (boost) mode} */
        public boolean isBoost() {
            return outputPercent == BOOST;
        }

        @Override public Class<OutputChangeResponse> responseType() {
            return OutputChangeResponse.class;
        }

        /** Returns a string representation of this message. */
        @Override public String toString() {
            return isBoost()
                    ? "Chlorinator output request: BOOST"
                    : String.format("Chlorinator output request: %d%%", outputPercent);
        }
    }

    /**
     * Status report sent by the chlorinator in response to a {@link OutputChangeRequest},
     * reporting current salt concentration and any active alert conditions.
     */
    public static class OutputChangeResponse extends Message {
        /** Salt concentration in parts per million (reported in increments of 50 ppm). */
        public final int saltPpm;

        /** Unmodifiable set of active alerts; empty if the cell is operating normally. */
        public final Set<Alert> alerts;

        OutputChangeResponse(byte dst, byte cmd, byte[] data) {
            super(dst, cmd, data);
            assert cmd == CORS;
            if (data.length < 2)
                throw new IllegalArgumentException("Expected at least 2 data bytes, got " + data.length);

            this.saltPpm = PentairBus.toInt(data[0]) * 50;
            this.alerts = Alert.fromStatusByte(data[1]);
        }

        /** Returns a string representation of this message. */
        @Override public String toString() {
            return alerts.isEmpty()
                    ? String.format("Salt: %d ppm, Status: OK", saltPpm)
                    : String.format("Salt: %d ppm, Alerts: %s", saltPpm, alerts);
        }
    }
}
