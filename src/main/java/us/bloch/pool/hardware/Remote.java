/*
 * Copyright (c) 2016-2026 Joshua Bloch
 * SPDX-License-Identifier: MIT
 */

package us.bloch.pool.hardware;

import java.util.Arrays;
import java.util.List;
import java.util.Objects;

import static us.bloch.pool.hardware.PentairBusCodes.Operation.RLC;
import static us.bloch.pool.hardware.PentairBusCodes.Operation.RLQ;
import static us.bloch.pool.hardware.PentairBusCodes.Operation.RLS;
import static us.bloch.pool.hardware.PentairBusCodes.Protocol.CP;
import static us.bloch.pool.hardware.PentairBusCodes.Station.CTL;
import static us.bloch.pool.hardware.PentairBusCodes.Station.RSL;

/**
 * Message types used for controlling a simple remote (e.g., QuickTouch).
 */
public class Remote {
    private Remote() {}

    /**
     * Message sent to the pool controller to request the current layout for the QuickTouch remote.
     */
    public static class LayoutQuery extends StandardMessage
            implements RequestMessage<LayoutStatus> {
        /** An instance of this message that can be placed on the bus to query the remote layout. */
        public static final LayoutQuery INSTANCE = new LayoutQuery(CP, CTL, RSL, RLQ, new byte[]{ 0x01 });

        LayoutQuery(byte ver, byte dst, byte src, byte cmd, byte[] data) {
            super(ver, dst, src, cmd, data);
            assert cmd == RLQ;
        }

        @Override public Class<LayoutStatus> responseType() {
            return LayoutStatus.class;
        }

        /** Returns a string form for this message. */
        @Override public String toString() {
            return "Remote layout requested";
        }
    }

    /** Message sent by the pool controller to describe the QuickTouch remote layout. */
    public static class LayoutStatus extends StandardMessage {
        /**
         * An unmodifiable four-element list of the circuits assigned to the QuickTouch remote rows.
         * An element is {@code null} if the corresponding row's circuit code is unrecognized.
         */
        public final List<PentairBus.Circuit> remoteRows;

        LayoutStatus(byte ver, byte dst, byte src, byte cmd, byte[] data) {
            super(ver, dst, src, cmd, data);
            assert cmd == RLS;

            remoteRows = parseRows(data);
        }

        /** Returns a string form for this message. */
        @Override public String toString() {
            return "Remote rows: " + remoteRows;
        }
    }

    /**
     * Message sent to the pool controller to configure the four button rows of a QuickTouch remote.
     * Elicits a {@link StateChangeResponse}.
     */
    public static class LayoutChangeRequest extends StandardMessage
            implements RequestMessage<StateChangeResponse> {
        /**
         * An unmodifiable four-element list of the circuits to assign to the QuickTouch remote rows.
         * A {@code null} element represents an unassigned row (encoded as {@code 0x00}).
         */
        public final List<PentairBus.Circuit> remoteRows;

        LayoutChangeRequest(byte ver, byte dst, byte src, byte cmd, byte[] data) {
            super(ver, dst, src, cmd, data);
            assert cmd == RLC;

            remoteRows = parseRows(data);
        }

        /**
         * Creates a request to assign the specified four circuits to the QuickTouch remote rows
         * (top to bottom). A {@code null} element leaves the corresponding row unassigned.
         *
         * @param remoteRows a four-element list of circuits (elements may be {@code null})
         * @throws NullPointerException if {@code remoteRows} is null
         * @throws IllegalArgumentException if {@code remoteRows.size() != 4}
         */
        public LayoutChangeRequest(List<PentairBus.Circuit> remoteRows) {
            this(CP, CTL, RSL, RLC, encodeRows(remoteRows));
        }

        /**
         * Creates a request to assign the specified circuits to the four QuickTouch remote rows
         * (top to bottom). Any argument may be {@code null} to leave that row unassigned.
         *
         * @param row1 circuit for row 1 (top), or {@code null} if unassigned
         * @param row2 circuit for row 2, or {@code null} if unassigned
         * @param row3 circuit for row 3, or {@code null} if unassigned
         * @param row4 circuit for row 4 (bottom), or {@code null} if unassigned
         */
        public LayoutChangeRequest(PentairBus.Circuit row1, PentairBus.Circuit row2,
                PentairBus.Circuit row3, PentairBus.Circuit row4) {
            this(Arrays.asList(row1, row2, row3, row4));
        }

        private static byte[] encodeRows(List<PentairBus.Circuit> remoteRows) {
            Objects.requireNonNull(remoteRows, "Remote rows must not be null.");
            if (remoteRows.size() != 4)
                throw new IllegalArgumentException("Expected 4 remote rows, got " + remoteRows.size());
            byte[] payload = new byte[4];
            for (int i = 0; i < 4; i++) {
                PentairBus.Circuit c = remoteRows.get(i);
                payload[i] = c == null ? 0x00 : c.code();
            }
            return payload;
        }

        @Override public Class<StateChangeResponse> responseType() {
            return StateChangeResponse.class;
        }

        /** Returns a string form for this message. */
        @Override public String toString() {
            return "Set remote rows: " + remoteRows;
        }
    }

    private static List<PentairBus.Circuit> parseRows(byte[] data) {
        if (data.length < 4)
            throw new IllegalArgumentException("Expected at least 4 data bytes, got " + data.length);
        PentairBus.Circuit[] rows = new PentairBus.Circuit[4];
        for (int i = 0; i < 4; i++)
            rows[i] = PentairBus.Circuit.forCode(data[i]);
        return List.of(rows);
    }
}
