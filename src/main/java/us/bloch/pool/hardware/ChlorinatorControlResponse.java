package us.bloch.pool.hardware;

import static us.bloch.pool.hardware.PentairBusCodes.ChlorinatorOperation.*;

/**
 * Acknowledgment sent by the chlorinator in response to a {@link ChlorinatorControlRequest}.
 */
public class ChlorinatorControlResponse extends ChlorinatorMessage {
    ChlorinatorControlResponse(byte dst, byte cmd, byte[] data) {
        super(dst, cmd, data);
        assert cmd == CTL_RSP;
    }

    /** Returns a string representation of this message. */
    @Override public String toString() {
        return "Chlorinator control ack.";
    }
}
