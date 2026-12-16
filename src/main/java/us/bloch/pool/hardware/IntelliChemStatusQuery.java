/*
 * Copyright (c) 2016-2026 Joshua Bloch
 * SPDX-License-Identifier: MIT
 */

package us.bloch.pool.hardware;

import static us.bloch.pool.hardware.PentairBusCodes.Operation.ICQ;

/**
 * Periodic status/keepalive poll sent by the pool controller to an IntelliChem chemical
 * controller (station {@code 0x90}). Even on systems without an IntelliChem installed, Pentair
 * controllers emit this poll regularly on the RS-485 bus.
 */
public class IntelliChemStatusQuery extends StandardMessage {
    IntelliChemStatusQuery(byte ver, byte dst, byte src, byte cmd, byte[] data) {
        super(ver, dst, src, cmd, data);
        assert cmd == ICQ;
    }

    /** Returns a string form for this message. */
    @Override public String toString() {
        return "IntelliChem status request.";
    }
}
