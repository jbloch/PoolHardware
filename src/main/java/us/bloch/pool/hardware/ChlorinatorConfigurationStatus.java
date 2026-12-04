package us.bloch.pool.hardware;

import java.nio.charset.StandardCharsets;
import java.util.Set;

import static us.bloch.pool.hardware.PentairBusCodes.Operation.*;

/**
 * Chlorinator configuration and status message issued by the pool controller in response to a
 * {@link ChlorinatorConfigurationQuery} message.
 */
public class ChlorinatorConfigurationStatus extends StandardMessage {
    /** Whether the chlorinator is enabled in the pool controller. */
    public final boolean enabled;

    /** Pool sanitizer output setpoint, in percent ({@code 0–100}). */
    public final int poolSetpoint;

    /** Spa sanitizer output setpoint, in percent ({@code 0–100}). */
    public final int spaSetpoint;

    /** Salt concentration in parts per million (reported in increments of 50 ppm). */
    public final int saltPpm;

    /** Unmodifiable set of active chlorinator alerts; empty if operating normally. */
    public final Set<PentairBus.ChlorinatorAlert> alerts;

    /** Remaining super-chlorination duration in hours ({@code 0} if not super-chlorinating). */
    public final int superChlorHours;

    /** Model name reported by the chlorinator (e.g., {@code "Intellichlor--60"}). */
    public final String model;

    ChlorinatorConfigurationStatus(byte ver, byte dst, byte src, byte cmd, byte[] data) {
        super(ver, dst, src, cmd, data);
        assert cmd == CCS;
        if (data.length < 6)
            throw new IllegalArgumentException("Expected at least 6 data bytes, got " + data.length);

        int b0 = PentairBus.toInt(data[0]);
        this.enabled = (b0 & 0x01) != 0;
        this.spaSetpoint = b0 >>> 1;
        this.poolSetpoint = PentairBus.toInt(data[1]);
        this.saltPpm = PentairBus.toInt(data[3]) * 50;
        this.alerts = PentairBus.ChlorinatorAlert.fromStatusByte(data[4]);
        this.superChlorHours = PentairBus.toInt(data[5]);
        this.model = data.length > 6
                ? new String(data, 6, data.length - 6, StandardCharsets.US_ASCII)
                        .replace("\0", "").trim()
                : "";
    }

    /** Returns a string representation of this message. */
    @Override public String toString() {
        String statusStr = alerts.isEmpty() ? "OK" : alerts.toString();
        String modelStr = model.isEmpty() ? "" : ", Model: " + model;
        return String.format(
                "Enabled: %s, Pool: %d%%, Spa: %d%%, Salt: %d ppm, Status: %s, Super-chlor: %dh%s",
                enabled, poolSetpoint, spaSetpoint, saltPpm, statusStr, superChlorHours, modelStr);
    }
}
