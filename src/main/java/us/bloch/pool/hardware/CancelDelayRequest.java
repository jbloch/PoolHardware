/*
 * Copyright (c) 2016-2026 Joshua Bloch
 * SPDX-License-Identifier: MIT
 */

package us.bloch.pool.hardware;

import static us.bloch.pool.hardware.PentairBusCodes.Operation.DLC;
import static us.bloch.pool.hardware.PentairBusCodes.Protocol.CP;
import static us.bloch.pool.hardware.PentairBusCodes.Station.CTL;
import static us.bloch.pool.hardware.PentairBusCodes.Station.RSL;

/**
 * Message sent to the pool controller to cancel any active delay (such as a heater cooldown or
 * valve delay). Elicits a {@link StateChangeResponse}.
 */
public class CancelDelayRequest extends StandardMessage
        implements RequestMessage<StateChangeResponse> {
    /** An instance of this message that can be placed on the bus to cancel an active delay. */
    public static final CancelDelayRequest INSTANCE
            = new CancelDelayRequest(CP, CTL, RSL, DLC, new byte[]{ 0x00 });

    CancelDelayRequest(byte ver, byte dst, byte src, byte cmd, byte[] data) {
        super(ver, dst, src, cmd, data);
        assert cmd == DLC;
    }

    @Override public Class<StateChangeResponse> responseType() {
        return StateChangeResponse.class;
    }

    /** Returns a string form for this message. */
    @Override public String toString() {
        return "Cancel delay request.";
    }
}
