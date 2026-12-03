package us.bloch.pool.hardware;

import static us.bloch.pool.hardware.PentairBusCodes.Operation.*;
import static us.bloch.pool.hardware.PentairBusCodes.Protocol.*;
import static us.bloch.pool.hardware.PentairBusCodes.Station.*;

/**
 * A Temperature (and heat) status request. This message elicits a {@link HeatStatus} message
 * from the controller that includes the pool and spa seek temperatures.
 */
public class HeatStatusQuery extends RequestMessage<HeatStatus> {
    public static final HeatStatusQuery INSTANCE
            = new HeatStatusQuery(CP, CTL, RSL, HSQ, new byte[0]);

    HeatStatusQuery(byte ver, byte dst, byte src, byte cmd, byte[] data) {
        super(ver, dst, src, cmd, data, HeatStatus.class);

        assert cmd == HSQ;
    }

    /** Returns a string form for this message. */
    public String toString() {
        return "Heat status request.";
    }
}
