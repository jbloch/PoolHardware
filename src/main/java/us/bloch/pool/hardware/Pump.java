package us.bloch.pool.hardware;

import java.time.LocalTime;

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
        public String toString() {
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

        Status(byte ver, byte dst, byte src, byte cmd, byte[] data) {
            super(ver, dst, src, cmd, data);
            assert cmd == PSM;

            powerState = PowerState.forCode(data[0]);
            powerInWatts = PentairBus.toInt(data[3], data[4]);
            speedInRpm = PentairBus.toInt(data[5], data[6]);
            time = LocalTime.of(data[13], data[14]);
        }

        /** Returns a string form for this message. */
        public String toString() {
            return String.format("%s: Pump %s, Speed: %d RPM, Power: %d watts",
                    time.format(SystemStatus.TIME_FORMATTER), powerState, speedInRpm, powerInWatts);
        }
    }

    /**
     * Sets the pump's control regimen (in request form), or indicates that such a request was
     * received (in response form).
     */
    public static class ControlRegimenMessage extends StandardMessage {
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

        /** Returns the String form for this message. */
        public String toString() {
            return String.format("Pump control regimen %s: %s", requestOrResponse, regimen);
        }
    }

    /**
     * Turns the pump on or off (in request form), or indicates that such a request was received (in
     * response form).
     */
    public static class PowerStateMessage extends StandardMessage {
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

        /** Returns a string form for this message. */
        public String toString() {
            return String.format("Pump power state %s: %s", requestOrResponse, powerState);
        }
    }

    /**
     * Sets the pump speed (in its request form), and indicates that such a request was received (in its
     * response form).
     */
    public static class SpeedMessage extends StandardMessage {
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

        /** Returns a string form for this message. */
        public String toString() {
            return String.format("Pump speed %s: %d", requestOrResponse, speed);
        }
    }
}
