/*
 * Copyright (c) 2016-2026 Joshua Bloch
 * SPDX-License-Identifier: MIT
 */

package us.bloch.pool.hardware;

import static us.bloch.pool.hardware.PentairBusCodes.Operation.CLQ;
import static us.bloch.pool.hardware.PentairBusCodes.Protocol.CP;
import static us.bloch.pool.hardware.PentairBusCodes.Station.CTL;
import static us.bloch.pool.hardware.PentairBusCodes.Station.RSL;

/**
 * A request for the pool controller's current clock and calendar settings. Elicits a
 * {@link ClockStatus} message from the controller.
 */
public class ClockStatusQuery extends StandardMessage implements RequestMessage<ClockStatus> {
    /** An instance of this message that can be placed on the bus to query the controller clock. */
    public static final ClockStatusQuery INSTANCE
            = new ClockStatusQuery(CP, CTL, RSL, CLQ, new byte[0]);

    ClockStatusQuery(byte ver, byte dst, byte src, byte cmd, byte[] data) {
        super(ver, dst, src, cmd, data);
        assert cmd == CLQ;
    }

    @Override public Class<ClockStatus> responseType() {
        return ClockStatus.class;
    }

    /** Returns a string form for this message. */
    @Override public String toString() {
        return "Clock status request.";
    }
}
