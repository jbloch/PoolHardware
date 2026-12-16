/*
 * Copyright (c) 2016-2026 Joshua Bloch
 * SPDX-License-Identifier: MIT
 */

package us.bloch.pool.hardware;

import static us.bloch.pool.hardware.PentairBusCodes.Operation.FVS;

/**
 * Firmware version message issued by the pool controller in response to a
 * {@link FirmwareVersionQuery}.
 */
public class FirmwareVersionStatus extends StandardMessage {
    /** Major firmware version number (e.g., {@code 2} in {@code "2.070"}). */
    public final int majorVersion;

    /** Minor firmware version number (e.g., {@code 70} in {@code "2.070"}). */
    public final int minorVersion;

    /** Formatted firmware version string (e.g., {@code "2.070"}). */
    public final String version;

    FirmwareVersionStatus(byte ver, byte dst, byte src, byte cmd, byte[] data) {
        super(ver, dst, src, cmd, data);
        assert cmd == FVS;
        if (data.length < 3)
            throw new IllegalArgumentException("Expected at least 3 data bytes, got " + data.length);

        majorVersion = PentairBus.toInt(data[1]);
        minorVersion = PentairBus.toInt(data[2]);
        version = String.format("%d.%03d", majorVersion, minorVersion);
    }

    /** Returns a string form for this message. */
    @Override public String toString() {
        return "Controller firmware version: " + version;
    }
}
