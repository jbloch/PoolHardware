/*
 * Copyright (c) 2016-2026 Joshua Bloch
 * SPDX-License-Identifier: MIT
 */

package us.bloch.pool.hardware;

import static us.bloch.pool.hardware.PentairBusCodes.Operation.*;

/**
 *  Message sent by pool controller to acknowledge state change request.
 */
public class StateChangeResponse extends StandardMessage {
    /** The opcode of the state-change request being acknowledged. */
    public final byte acknowledgedCommand;

    StateChangeResponse(byte ver, byte dst, byte src, byte cmd, byte[] data) {
        super(ver, dst, src, cmd, data);
        assert cmd == SCR;
        if (data.length < 1)
            throw new IllegalArgumentException("Expected at least 1 data byte, got " + data.length);

        acknowledgedCommand = data[0];
    }

    /** Returns a string form for this message. */
    @Override public String toString() {
        String name = PentairBusCodes.Operation.cpNameOf(acknowledgedCommand);
        return name != null
                ? String.format("State change request acknowledged (%s, 0x%02x)", name, acknowledgedCommand)
                : String.format("State change request acknowledged (0x%02x)", acknowledgedCommand);
    }
}
