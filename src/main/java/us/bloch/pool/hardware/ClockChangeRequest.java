/*
 * Copyright (c) 2016-2026 Joshua Bloch
 * SPDX-License-Identifier: MIT
 */

package us.bloch.pool.hardware;

import java.time.LocalDateTime;

import static us.bloch.pool.hardware.PentairBusCodes.Operation.CLC;
import static us.bloch.pool.hardware.PentairBusCodes.Protocol.CP;
import static us.bloch.pool.hardware.PentairBusCodes.Station.CTL;
import static us.bloch.pool.hardware.PentairBusCodes.Station.RSL;

/**
 * Message sent to the pool controller to set the real-time clock / calendar.
 */
public class ClockChangeRequest extends StandardMessage
        implements RequestMessage<StateChangeResponse> {
    /** The date and time reported in this message. */
    public final LocalDateTime dateAndTime;

    ClockChangeRequest(byte ver, byte dst, byte src, byte cmd, byte[] data) {
        super(ver, dst, src, cmd, data);
        assert cmd == CLC;

        dateAndTime = ClockStatus.localDateTimeFromBytes(data);
    }

    /**
     * Creates a clock change request to set the controller's clock to the specified date and time.
     *
     * @param dt the desired date and time for the controller's clock
     * @throws NullPointerException if {@code dt} is null
     */
    public ClockChangeRequest(LocalDateTime dt) {
        this(CP, CTL, RSL, CLC, new byte[]{
                (byte) dt.getHour(), (byte) dt.getMinute(), 0,
                (byte) dt.getDayOfMonth(), (byte) dt.getMonthValue(), (byte) (dt.getYear() - 2000)
        });
    }

    @Override public Class<StateChangeResponse> responseType() {
        return StateChangeResponse.class;
    }

    /** Returns a string form for this date/time change request. */
    public String toString() {
        // todo Use DateTimeFormatter to return a more reasonably string
        return String.format("Set clock to %s", dateAndTime.format(SystemStatus.TIME_FORMATTER));
    }
}

