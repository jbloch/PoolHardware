/*
 * Copyright (c) 2016-2026 Joshua Bloch
 * SPDX-License-Identifier: MIT
 */

package us.bloch.pool.hardware;

import static us.bloch.pool.hardware.PentairBusCodes.Operation.FVQ;
import static us.bloch.pool.hardware.PentairBusCodes.Protocol.CP;
import static us.bloch.pool.hardware.PentairBusCodes.Station.CTL;
import static us.bloch.pool.hardware.PentairBusCodes.Station.RSL;

/**
 * A request for the pool controller's firmware version. Elicits a {@link FirmwareVersionStatus}
 * message from the controller.
 */
public class FirmwareVersionQuery extends StandardMessage
        implements RequestMessage<FirmwareVersionStatus> {
    /** An instance of this message that can be placed on the bus to query firmware version. */
    public static final FirmwareVersionQuery INSTANCE
            = new FirmwareVersionQuery(CP, CTL, RSL, FVQ, new byte[0]);

    FirmwareVersionQuery(byte ver, byte dst, byte src, byte cmd, byte[] data) {
        super(ver, dst, src, cmd, data);
        assert cmd == FVQ;
    }

    @Override public Class<FirmwareVersionStatus> responseType() {
        return FirmwareVersionStatus.class;
    }

    /** Returns a string form for this message. */
    @Override public String toString() {
        return "Firmware version request.";
    }
}
