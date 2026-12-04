package us.bloch.pool.hardware;

import static us.bloch.pool.hardware.PentairBusCodes.Operation.*;
import static us.bloch.pool.hardware.PentairBusCodes.Protocol.*;
import static us.bloch.pool.hardware.PentairBusCodes.Station.*;

/**
 * Request sent to the pool controller to query its IntelliChlor configuration and status.
 * Elicits a {@link ChlorinatorConfigurationStatus} message from the controller.
 */
public class ChlorinatorConfigurationQuery extends StandardMessage
        implements RequestMessage<ChlorinatorConfigurationStatus> {
    /** An instance of this message that can be placed on the bus to query chlorinator status. */
    public static final ChlorinatorConfigurationQuery INSTANCE
            = new ChlorinatorConfigurationQuery(CP, CTL, RSL, CCQ, new byte[] { 0x00 });

    ChlorinatorConfigurationQuery(byte ver, byte dst, byte src, byte cmd, byte[] data) {
        super(ver, dst, src, cmd, data);
        assert cmd == CCQ;
    }

    @Override public Class<ChlorinatorConfigurationStatus> responseType() {
        return ChlorinatorConfigurationStatus.class;
    }

    /** Returns a string representation of this message. */
    @Override public String toString() {
        return "Chlorinator configuration request.";
    }
}
