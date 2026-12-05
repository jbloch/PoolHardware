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

        /** Returns true if the given station code represents a pump. */
        static boolean isPump(byte station) { return (station & 0xf0) == 0x60; }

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
         * (*C), and 0xc0 = query/get (*Q). (0x01 and 0x02 are controller ack and system broadcast.)
         */

        /** SystemStatus */
        static final byte SYS = (byte) 0x02;

        /** ClockStatus */
        static final byte CLS = (byte) 0x05;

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

        /** CircuitStateChangeRequest */
        static final byte CSC = (byte) 0x86;

        /** StateChangeResponse */
        static final byte SCR = (byte) 0x01;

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
