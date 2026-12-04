package us.bloch.pool.hardware;

import static us.bloch.pool.hardware.PentairBusCodes.ChlorinatorOperation.*;
import static us.bloch.pool.hardware.PentairBusCodes.Station.*;

/**
 * Query sent from the pool controller to the chlorinator requesting its version and model name.
 * Elicits a {@link ChlorinatorModelResponse}.
 */
public class ChlorinatorModelQuery extends ChlorinatorMessage
        implements RequestMessage<ChlorinatorModelResponse> {
    /** An instance of this message targeting chlorinator #1. */
    public static final ChlorinatorModelQuery INSTANCE
            = new ChlorinatorModelQuery(CHL, MDL_QRY, new byte[] { 0x00 });

    ChlorinatorModelQuery(byte dst, byte cmd, byte[] data) {
        super(dst, cmd, data);
        assert cmd == MDL_QRY;
    }

    @Override public Class<ChlorinatorModelResponse> responseType() {
        return ChlorinatorModelResponse.class;
    }

    /** Returns a string representation of this message. */
    @Override public String toString() {
        return "Chlorinator model query.";
    }
}
