package us.bloch.pool.hardware;

import static us.bloch.pool.hardware.PentairBusCodes.ChlorinatorOperation.*;
import static us.bloch.pool.hardware.PentairBusCodes.Station.*;

/**
 * Periodic control/keepalive poll sent from the pool controller to the chlorinator, keeping the
 * cell under external controller management. Elicits a {@link ChlorinatorControlResponse}.
 */
public class ChlorinatorControlRequest extends ChlorinatorMessage
        implements RequestMessage<ChlorinatorControlResponse> {
    /** An instance of this message targeting chlorinator #1. */
    public static final ChlorinatorControlRequest INSTANCE
            = new ChlorinatorControlRequest(CHL, CTL_REQ, new byte[] { 0x00 });

    ChlorinatorControlRequest(byte dst, byte cmd, byte[] data) {
        super(dst, cmd, data);
        assert cmd == CTL_REQ;
    }

    @Override public Class<ChlorinatorControlResponse> responseType() {
        return ChlorinatorControlResponse.class;
    }

    /** Returns a string representation of this message. */
    @Override public String toString() {
        return "Chlorinator control poll.";
    }
}
