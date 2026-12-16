/*
 * Copyright (c) 2016-2026 Joshua Bloch
 * SPDX-License-Identifier: MIT
 */

package us.bloch.pool.hardware;

/**
 * Hexadecimal constants that comprise the "nouns and verbs" of the byte codes on the Pentair bus.
 * The names of these constants are essentially mnemonics for the language spoken on the
 * Pentair bus. These mnemonics are our own, unrelated to any mnemonics that Pentair may use
 * internally. This class (and its nested classes) are noninstantiable. They are merely
 * containers for numerical constants.
 */
class PentairBusCodes {
    private PentairBusCodes() {}

    /**
     * The protocol number that occupies the first (post-header) byte of each message. The
     * meaning of the opcode (the fourth byte) varies depending on the protocol.
     */
    static class Protocol {
        private Protocol() {}

        /** This is the "common" protocol, used by devices other than the IntelliFlo/Pro pump. */
        static final byte CP = (byte) 0x01;

        /** This is the pump protocol, used by all messages to and from the IntelliFlo/Pro pump. */
        static final byte PP = (byte) 0x00;
    }

    /**
     * The "station" codes that occupy the second and third (post-header) bytes of each message,
     * which represent the source and destination of the message.
     */
    static class Station {
        private Station() {}

        /** The controller (e.g., IntelliTouch, SunTouch) */
        static final byte CTL = (byte) 0x10;

        /** Basic remote transceiver (e.g., QuickTouch) */
        static final byte RQT = (byte) 0x48;

        /** Fancy remote transceiver (e.g., ScreenLogic) */
        static final byte RSL = (byte) 0x22;

        /** The pump (IntelliFlo / IntelliPro). In a multipump system, pumps are 0x60 - 0x6f */
        static final byte PMP = (byte) 0x60;

        /** A broadcast message (i.e., "all interested recipients") */
        static final byte BDC = (byte) 0x0f;

        /** Chlorinator #1 (IntelliChlor / iChlor). In a multi-chlorinator system, 0x50 - 0x53. */
        static final byte CHL = (byte) 0x50;

        /** The controller address used in chlorinator-protocol replies from the salt cell. */
        static final byte CCTL = (byte) 0x00;

        /** Chemical controller (IntelliChem). In a multi-unit system, 0x90 - 0x9f. */
        static final byte CHM = (byte) 0x90;

        /** Returns true if the given station code represents a pump. */
        static boolean isPump(byte station) { return (station & 0xf0) == 0x60; }

        /** Returns true if the given station code represents an IntelliChem chemical controller. */
        static boolean isChemController(byte station) { return (station & 0xf0) == 0x90; }

        /** Returns true if the given station code is a valid chlorinator-protocol destination. */
        static boolean isChlorinatorAddress(byte station) {
            return station == CCTL || (station >= CHL && station <= CHL + 3);
        }
    }

    /**
     * The "opcodes" that occupy the fourth (post-header) byte of each standard message, and
     * describe its function.
     */
    static class Operation {
        private Operation() {}

        /*
         * These opcodes are used with protocol CP. Each family has a 6-bit base noun (0x00-0x3f),
         * with the top two bits encoding the verb: 0x00 = status/report (*S), 0x80 = change/set
         * (*C), and 0xc0 = query/get (*Q). (0x01, 0x02, and 0xfc/0xfd are exceptions.)
         */

        /** SystemStatus */
        static final byte SYS = (byte) 0x02;

        /** ClockStatus */
        static final byte CLS = (byte) 0x05;

        /** ClockStatusQuery */
        static final byte CLQ = (byte) 0xc5;

        /** ClockChangeRequest */
        static final byte CLC = (byte) 0x85;

        /** HeatStatus */
        static final byte HTS = (byte) 0x08;

        /** HeatStatusQuery */
        static final byte HTQ = (byte) 0xc8;

        /** HeatConfigurationChangeRequest */
        static final byte HTC = (byte) 0x88;

        /** Chlorinator.Status */
        static final byte CCS = (byte) 0x19;

        /** Chlorinator.StatusQuery */
        static final byte CCQ = (byte) 0xd9;

        /** Chlorinator.ConfigurationChangeRequest */
        static final byte CCC = (byte) 0x99;

        /** Remote.LayoutStatus */
        static final byte RLS = (byte) 0x21;

        /** Remote.LayoutQuery */
        static final byte RLQ = (byte) 0xe1;

        /** Remote.LayoutChangeRequest */
        static final byte RLC = (byte) 0xa1;

        /** CancelDelayRequest */
        static final byte DLC = (byte) 0x83;

        /** CircuitStateChangeRequest */
        static final byte CSC = (byte) 0x86;

        /** FirmwareVersionStatus */
        static final byte FVS = (byte) 0xfc;

        /** FirmwareVersionQuery */
        static final byte FVQ = (byte) 0xfd;

        /** StateChangeResponse */
        static final byte SCR = (byte) 0x01;

        /** Returns the mnemonic for a known CP opcode, or {@code null} if unrecognized. */
        static String cpNameOf(byte cmd) {
            return switch (cmd) {
                case SYS -> "SYS";
                case CLS -> "CLS";
                case CLQ -> "CLQ";
                case CLC -> "CLC";
                case HTS -> "HTS";
                case HTQ -> "HTQ";
                case HTC -> "HTC";
                case CCS -> "CCS";
                case CCQ -> "CCQ";
                case CCC -> "CCC";
                case RLS -> "RLS";
                case RLQ -> "RLQ";
                case RLC -> "RLC";
                case DLC -> "DLC";
                case CSC -> "CSC";
                case FVS -> "FVS";
                case FVQ -> "FVQ";
                case SCR -> "SCR";
                default  -> null;
            };
        }

        /*
         * Intentionally omitted CP opcodes — SunTouch schedules (0xDE / 0x1E / 0x9E):
         *
         * Reverse-engineered on SunTouch firmware 2.070:
         *  - Query (0xDE): Sending CP, dst=CTL, src=RSL, cmd=0xDE (payload ignored; [] and [0..5]
         *    yield the same reply) elicits a 16-byte broadcast (dst=BDC, cmd=0x1E):
         *      bytes 0..3   : 00 00 00 00 (reserved)
         *      bytes 4..9   : schedule slot 0 (6 bytes)
         *      bytes 10..15 : schedule slot 1 (6 bytes)
         *    Each 6-byte slot is [circuitCode, flags (0x00), startMinHi, startMinLo, endMinHi,
         *    endMinLo], with start/end in big-endian minutes since midnight (e.g., 0x01e0 = 08:00,
         *    0x03c0 = 16:00). An unused slot is all zeros (circuitCode == 0).
         *  - Only 2 of the SunTouch's 4 schedule slots are exposed; slots 2-3 are not accessible
         *    over RS-485. (EasyTouch/IntelliTouch schedule queries 0xD1 [1..4] return 0x11 frames
         *    containing unrelated EEPROM bytes on SunTouch.)
         *  - Write (0x9E): Sending a modified 16-byte 0x1E payload back with cmd=0x9E elicits a
         *    StateChangeResponse ack (0x01 [0x9e]), but does not modify the stored schedule.
         *
         * Omitted from the public API ("when in doubt, leave it out"): read-only, SunTouch-specific,
         * and blind to slots 2-3, with no known way to program schedules over RS-485.
         */

        /*
         * These opcodes are used with protocol PP.
         */

        /** Pump.SpeedMessage (The R in the mnemonic stands for RPM) */
        static final byte PRM = (byte) 0x01;

        /** Pump.ControlRegimenMessage */
        static final byte PCM = (byte) 0x04;

        /** Pump.PowerStateMessage */
        static final byte PPM = (byte) 0x06;

        /** Pump.StatusRequest or Pump.Status, depending on recipient */
        static final byte PSM = (byte) 0x07;

        /** IntelliChemStatusQuery (controller -> IntelliChem status/keepalive poll) */
        static final byte ICQ = (byte) 0xd2;
    }

    /**
     * Opcodes used in direct chlorinator messages between the pool controller and an IntelliChlor / iChlor
     * salt water chlorine generator ({@code 0x10 0x02 ... 0x10 0x03}).
     */
    static class ChlorinatorOperation {
        private ChlorinatorOperation() {}

        /** Chlorinator.ControlRequest (controller -> chlorinator keepalive / takeover poll) */
        static final byte CCRQ = (byte) 0x00;

        /** Chlorinator.ControlResponse (chlorinator -> controller keepalive ack) */
        static final byte CCRS = (byte) 0x01;

        /** Chlorinator.ModelResponse (chlorinator -> controller version & model name) */
        static final byte CMRS = (byte) 0x03;

        /** Chlorinator.OutputChangeRequest (controller -> chlorinator output percentage / boost) */
        static final byte CORQ = (byte) 0x11;

        /** Chlorinator.OutputChangeResponse (chlorinator -> controller salt concentration & alert flags) */
        static final byte CORS = (byte) 0x12;

        /** Chlorinator.ModelQuery (controller -> chlorinator model/version query) */
        static final byte CMQY = (byte) 0x14;
    }
}
