package us.bloch.pool.hardware;

import java.util.Set;

import static us.bloch.pool.hardware.PentairBusCodes.ChlorinatorOperation.*;

/**
 * Status report sent by the chlorinator in response to a {@link ChlorinatorOutputRequest},
 * reporting current salt concentration and any active alert conditions.
 */
public class ChlorinatorStatus extends ChlorinatorMessage {
    /** Salt concentration in parts per million (reported in increments of 50 ppm). */
    public final int saltPpm;

    /** Unmodifiable set of active alerts; empty if the cell is operating normally. */
    public final Set<PentairBus.ChlorinatorAlert> alerts;

    ChlorinatorStatus(byte dst, byte cmd, byte[] data) {
        super(dst, cmd, data);
        assert cmd == STS_RSP;
        if (data.length < 2)
            throw new IllegalArgumentException("Expected at least 2 data bytes, got " + data.length);

        this.saltPpm = PentairBus.toInt(data[0]) * 50;
        this.alerts = PentairBus.ChlorinatorAlert.fromStatusByte(data[1]);
    }

    /** Returns a string representation of this message. */
    @Override public String toString() {
        return alerts.isEmpty()
                ? String.format("Salt: %d ppm, Status: OK", saltPpm)
                : String.format("Salt: %d ppm, Alerts: %s", saltPpm, alerts);
    }
}
