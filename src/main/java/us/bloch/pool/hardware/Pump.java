/*
 * Copyright (c) 2016-2026 Joshua Bloch
 * SPDX-License-Identifier: MIT
 */

package us.bloch.pool.hardware;

import java.time.Duration;
import java.time.LocalTime;
import java.util.Objects;

import static us.bloch.pool.hardware.PentairBusCodes.Operation.*;
import static us.bloch.pool.hardware.PentairBusCodes.Protocol.PP;
import static us.bloch.pool.hardware.PentairBusCodes.Station.CTL;
import static us.bloch.pool.hardware.PentairBusCodes.Station.PMP;
import static us.bloch.pool.hardware.PentairBusCodes.Station.isPump;

/**
 * Message types and supporting enums for controlling a pump (e.g., IntelliFlo).
 */
public class Pump {
    private Pump() {}

    /**
     * The power state of a pump, either stopped or running. The unknown value is provided in case
     * we encounter some value that doesn't map to stopped or running on the bus. If this happens,
     * the situation should be investigated, and types modified appropriately.
     */
    public enum PowerState {
        /** The pump is stopped. */
        STOPPED,

        /** The pump is running. */
        RUNNING,

        /** The power state code is unknown and unexpected. */
        UNKNOWN;

        static PowerState forCode(byte code) {
            return switch (code) {
                case 0x04 -> STOPPED;
                case 0x0a -> RUNNING;
                default   -> UNKNOWN;
            };
        }

        byte code() {
            return switch (this) {
                case STOPPED -> 0x04;
                case RUNNING -> 0x0a;
                case UNKNOWN -> throw new IllegalArgumentException("Cannot encode UNKNOWN pump power state");
            };
        }
    }

    /**
     * A pump control regimen, either internal (wherein the pump acts as its own controller), or
     * external (wherein a separate pool controller directs pump operation). The unknown value is
     * provided in case we encounter some value that doesn't map to internal or external on the bus.
     * If this happens, the situation should be investigated, and types modified appropriately.
     */
    public enum ControlRegimen {
        /** The pump is controlling itself. */
        INTERNAL,

        /** An external controller (such as the SunTouch) is controlling the pump. */
        EXTERNAL,

        /** An unexpected and unknown regimen. */
        UNKNOWN;

        static ControlRegimen forCode(byte code) {
            return switch (code) {
                case -1 -> EXTERNAL;
                case 0  -> INTERNAL;
                default -> UNKNOWN;
            };
        }

        byte code() {
            return switch (this) {
                case EXTERNAL -> (byte) 0xff;
                case INTERNAL -> 0x00;
                case UNKNOWN  -> throw new IllegalArgumentException("Cannot encode UNKNOWN pump control regimen");
            };
        }
    }

    /**
     * Whether a pump message is a request or a response. Some pump message types (such as
     * {@link SpeedMessage}) exist in request and response forms, and this type is used to
     * indicate which of the two is applicable.
     */
    public enum RequestOrResponse {
        /** This is a request message. */
        REQUEST,

        /** This is a response message. */
        RESPONSE;

        /**
         * Given the destination of a pump request/response message, this method returns whether
         * it's a request or response.
         */
        static RequestOrResponse forDst(byte dst) {
            return isPump(dst) ? REQUEST : RESPONSE;
        }
    }

    /** Message sent to the pump to request its current status. */
    public static class StatusRequest extends StandardMessage implements RequestMessage<Status> {
        /** An instance of this class that can be placed on the bus to request pump status. */
        public static final StatusRequest INSTANCE = new StatusRequest(PP, PMP, CTL, PSM, new byte[0]);

        StatusRequest(byte ver, byte dst, byte src, byte cmd, byte[] data) {
            super(ver, dst, src, cmd, data);
            assert cmd == PSM;
        }

        @Override public Class<Status> responseType() {
            return Status.class;
        }

        /** Returns the string form of this pump status. */
        @Override public String toString() {
            return "Pump status requested.";
        }
    }

    /**
     * Pump status message, sent by the pump to report its status.
     */
    public static class Status extends StandardMessage {
        /** The time (as reported by the pump). */
        public final LocalTime time;

        /** The pump's power state (running or stopped). */
        public final PowerState powerState;

        /** The pump's current power consumption in watts. */
        public final int powerInWatts;

        /** The pump's current speed in RPM. */
        public final int speedInRpm;

        /** The pump error/fault code ({@code 0} indicates normal operation with no error). */
        public final int errorCode;

        /** The remaining run timer reported by the pump (e.g., 1 minute in external control mode). */
        public final Duration timer;

        Status(byte ver, byte dst, byte src, byte cmd, byte[] data) {
            super(ver, dst, src, cmd, data);
            assert cmd == PSM;

            powerState = PowerState.forCode(data[0]);
            powerInWatts = PentairBus.toInt(data[3], data[4]);
            speedInRpm = PentairBus.toInt(data[5], data[6]);
            errorCode = PentairBus.toInt(data[10]);
            timer = Duration.ofHours(PentairBus.toInt(data[11]))
                    .plusMinutes(PentairBus.toInt(data[12]));
            time = LocalTime.of(data[13], data[14]);
        }

        /** Returns a string form for this message. */
        @Override public String toString() {
            String base = String.format("%s: Pump %s, Speed: %d RPM, Power: %d watts",
                    time.format(SystemStatus.TIME_FORMATTER), powerState, speedInRpm, powerInWatts);
            return errorCode == 0 ? base : String.format("%s, Error: 0x%02x", base, errorCode);
        }
    }

    /**
     * Sets the pump's control regimen (in request form), or indicates that such a request was
     * received (in response form).
     */
    public static class ControlRegimenMessage extends StandardMessage
            implements RequestMessage<ControlRegimenMessage> {
        /** The control regimen for this pump (internal or external control). */
        public final ControlRegimen regimen;

        /** Whether this message is a request to change the regimen, or a response to such a request. */
        public final RequestOrResponse requestOrResponse;

        ControlRegimenMessage(byte ver, byte dst, byte src, byte cmd, byte[] data) {
            super(ver, dst, src, cmd, data);
            assert cmd == PCM;

            regimen = ControlRegimen.forCode(data[0]);
            requestOrResponse = RequestOrResponse.forDst(dst);
        }

        /**
         * Creates a request to set pump #1's control regimen to internal or external control.
         *
         * @param regimen the desired control regimen ({@link ControlRegimen#INTERNAL} or
         *        {@link ControlRegimen#EXTERNAL})
         * @throws NullPointerException if {@code regimen} is null
         * @throws IllegalArgumentException if {@code regimen} is {@link ControlRegimen#UNKNOWN}
         */
        public ControlRegimenMessage(ControlRegimen regimen) {
            this(PP, PMP, CTL, PCM, new byte[]{ Objects.requireNonNull(regimen, "Regimen must not be null.").code() });
        }

        @Override public Class<ControlRegimenMessage> responseType() {
            return ControlRegimenMessage.class;
        }

        /** Returns the String form for this message. */
        @Override public String toString() {
            return String.format("Pump control regimen %s: %s", requestOrResponse, regimen);
        }
    }

    /**
     * Turns the pump on or off (in request form), or indicates that such a request was received (in
     * response form).
     */
    public static class PowerStateMessage extends StandardMessage
            implements RequestMessage<PowerStateMessage> {
        /** The function of this message, either request or response. */
        public final RequestOrResponse requestOrResponse;

        /** The power state of this pump (on or off). */
        public final PowerState powerState;

        PowerStateMessage(byte ver, byte dst, byte src, byte cmd, byte[] data) {
            super(ver, dst, src, cmd, data);
            assert cmd == PPM;

            powerState = PowerState.forCode(data[0]);
            requestOrResponse = RequestOrResponse.forDst(dst);
        }

        /**
         * Creates a request to start or stop pump #1.
         *
         * @param powerState the desired power state ({@link PowerState#RUNNING} or
         *        {@link PowerState#STOPPED})
         * @throws NullPointerException if {@code powerState} is null
         * @throws IllegalArgumentException if {@code powerState} is {@link PowerState#UNKNOWN}
         */
        public PowerStateMessage(PowerState powerState) {
            this(PP, PMP, CTL, PPM,
                    new byte[]{ Objects.requireNonNull(powerState, "Power state must not be null.").code() });
        }

        @Override public Class<PowerStateMessage> responseType() {
            return PowerStateMessage.class;
        }

        /** Returns a string form for this message. */
        @Override public String toString() {
            return String.format("Pump power state %s: %s", requestOrResponse, powerState);
        }
    }

    /**
     * Sets the pump speed (in its request form), and indicates that such a request was received (in its
     * response form).
     */
    public static class SpeedMessage extends StandardMessage
            implements RequestMessage<SpeedMessage> {
        /** Requested pump speed in RPM. */
        public final int speed;

        /** Whether this message is a request or response. */
        public final RequestOrResponse requestOrResponse;

        SpeedMessage(byte ver, byte dst, byte src, byte cmd, byte[] data) {
            super(ver, dst, src, cmd, data);
            assert cmd == PRM;

            requestOrResponse = RequestOrResponse.forDst(dst);
            int speedIndex = requestOrResponse == RequestOrResponse.REQUEST ? 2 : 0;
            speed = PentairBus.toInt(data[speedIndex], data[speedIndex + 1]);
        }

        /**
         * Creates a request to set pump #1's live speed to the specified RPM (using register
         * {@code 0x02 0xC4}). Note that the pump must first be placed under external control via
         * {@link ControlRegimenMessage} and started via {@link PowerStateMessage}.
         *
         * @param speed desired pump speed in RPM, in {@code [0, 65535]} (pumps clamp to their
         *        configured min/max limits, typically 450–3450 RPM)
         * @throws IllegalArgumentException if {@code speed} is outside {@code [0, 65535]}
         */
        public SpeedMessage(int speed) {
            this(PP, PMP, CTL, PRM, encodeSpeed(speed));
        }

        private static byte[] encodeSpeed(int speed) {
            if (speed < 0 || speed > 0xffff)
                throw new IllegalArgumentException("Pump speed out of range: " + speed);
            return new byte[]{ 0x02, (byte) 0xc4, (byte) (speed >>> 8), (byte) speed };
        }

        @Override public Class<SpeedMessage> responseType() {
            return SpeedMessage.class;
        }

        /** Returns a string form for this message. */
        @Override public String toString() {
            return String.format("Pump speed %s: %d", requestOrResponse, speed);
        }
    }
}
