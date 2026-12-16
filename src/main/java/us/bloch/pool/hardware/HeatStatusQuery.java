/*
 * Copyright (c) 2016-2026 Joshua Bloch
 * SPDX-License-Identifier: MIT
 */

package us.bloch.pool.hardware;

import static us.bloch.pool.hardware.PentairBusCodes.Operation.*;
import static us.bloch.pool.hardware.PentairBusCodes.Protocol.*;
import static us.bloch.pool.hardware.PentairBusCodes.Station.*;

/**
 * A Temperature (and heat) status request. This message elicits a {@link HeatStatus} message
 * from the controller that includes the pool and spa seek temperatures.
 */
public class HeatStatusQuery extends StandardMessage implements RequestMessage<HeatStatus> {
    /** An instance of this message that can be placed on the bus to query heat status. */
    public static final HeatStatusQuery INSTANCE
            = new HeatStatusQuery(CP, CTL, RSL, HTQ, new byte[0]);

    HeatStatusQuery(byte ver, byte dst, byte src, byte cmd, byte[] data) {
        super(ver, dst, src, cmd, data);

        assert cmd == HTQ;
    }

    @Override public Class<HeatStatus> responseType() {
        return HeatStatus.class;
    }

    /** Returns a string form for this message. */
    public String toString() {
        return "Heat status request.";
    }
}
