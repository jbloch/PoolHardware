package us.bloch.pool.hardware;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static us.bloch.pool.hardware.PentairBusCodes.Operation.*;

/** Message sent by the pool controller to describe the QuickTouch remote layout. */
public class RemoteLayoutStatus extends StandardMessage {
    /**
     * An unmodifiable four-element list of the circuits assigned to the QuickTouch remote rows.
     * An element is {@code null} if the corresponding row's circuit code is unrecognized.
     */
    public final List<PentairBus.Circuit> remoteRows;

    RemoteLayoutStatus(byte ver, byte dst, byte src, byte cmd, byte[] data) {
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
