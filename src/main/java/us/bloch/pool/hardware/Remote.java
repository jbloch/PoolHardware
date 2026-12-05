package us.bloch.pool.hardware;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static us.bloch.pool.hardware.PentairBusCodes.Operation.RLQ;
import static us.bloch.pool.hardware.PentairBusCodes.Operation.RLS;

/**
 * Message types used for controlling a simple remote (e.g., QuickTouch).
 */
public class Remote {
    private Remote() {}

    /**
     *  Message sent to the pool controller to request the current layout for the QuickTouch remote.
     */
    public static class LayoutQuery extends StandardMessage
            implements RequestMessage<LayoutStatus> {
        LayoutQuery(byte ver, byte dst, byte src, byte cmd, byte[] data) {
            super(ver, dst, src, cmd, data);
            assert cmd == RLQ;
        }

        @Override public Class<LayoutStatus> responseType() {
            return LayoutStatus.class;
        }

        /** Returns a string form for this message. */
        public String toString() {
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

            PentairBus.Circuit[] rows = new PentairBus.Circuit[4];
            for (int i = 0; i < 4; i++)
                rows[i] = PentairBus.Circuit.forCode(data[i]);
            remoteRows = Collections.unmodifiableList(Arrays.asList(rows));
        }

        public String toString() {
            return "Remote rows: " + remoteRows;
        }
    }
}
