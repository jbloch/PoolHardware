package us.bloch.pool.hardware;

import static us.bloch.pool.hardware.PentairBusCodes.Operation.*;
import static us.bloch.pool.hardware.PentairBusCodes.Protocol.*;
import static us.bloch.pool.hardware.PentairBusCodes.Station.*;

/**
 * Request sent to the pool controller to change the IntelliChlor pool/spa output setpoints and
 * optional super-chlorination duration. Elicits a {@link StateChangeResponse}.
 */
public class ChlorinatorConfigurationChangeRequest extends StandardMessage
        implements RequestMessage<StateChangeResponse> {
    /** Maximum super-chlorination duration supported by Pentair controllers, in hours. */
    public static final int MAX_SUPER_CHLOR_HOURS = 24;

    /** Whether the chlorinator is enabled in the pool controller. */
    public final boolean enabled;

    /** Desired pool sanitizer output setpoint, in percent ({@code 0–100}). */
    public final int poolSetpoint;

    /** Desired spa sanitizer output setpoint, in percent ({@code 0–100}). */
    public final int spaSetpoint;

    /** Desired super-chlorination duration in hours ({@code 0} to disable). */
    public final int superChlorHours;

    ChlorinatorConfigurationChangeRequest(byte ver, byte dst, byte src, byte cmd, byte[] data) {
        super(ver, dst, src, cmd, data);
        assert cmd == CCC;
        if (data.length < 3)
            throw new IllegalArgumentException("Expected at least 3 data bytes, got " + data.length);

        int b0 = PentairBus.toInt(data[0]);
        this.enabled = (b0 & 0x01) != 0;
        this.spaSetpoint = b0 >>> 1;
        this.poolSetpoint = PentairBus.toInt(data[1]);
        int b2 = PentairBus.toInt(data[2]);
        this.superChlorHours = (b2 & 0x80) != 0 ? (b2 & 0x7f) : 0;
    }

    /**
     * Creates a request to configure the pool and spa chlorinator output setpoints (with
     * super-chlorination off).
     *
     * @param poolSetpoint desired pool output percentage, in {@code [0, 100]}
     * @param spaSetpoint desired spa output percentage, in {@code [0, 100]}
     * @throws IllegalArgumentException if either setpoint is outside {@code [0, 100]}
     */
    public ChlorinatorConfigurationChangeRequest(int poolSetpoint, int spaSetpoint) {
        this(poolSetpoint, spaSetpoint, 0);
    }

    /**
     * Creates a request to configure the pool and spa chlorinator output setpoints and
     * super-chlorination duration.
     *
     * @param poolSetpoint desired pool output percentage, in {@code [0, 100]}
     * @param spaSetpoint desired spa output percentage, in {@code [0, 100]}
     * @param superChlorHours desired super-chlorination duration in hours, in
     *        {@code [0, 24]} ({@code 0} disables super-chlorination)
     * @throws IllegalArgumentException if either setpoint is outside {@code [0, 100]}, or if
     *         {@code superChlorHours} is outside {@code [0, 24]}
     */
    public ChlorinatorConfigurationChangeRequest(int poolSetpoint, int spaSetpoint, int superChlorHours) {
        this(CP, CTL, RSL, CCC, encodePayload(poolSetpoint, spaSetpoint, superChlorHours));
    }

    private static byte[] encodePayload(int poolSetpoint, int spaSetpoint, int superChlorHours) {
        if (poolSetpoint < 0 || poolSetpoint > 100 || spaSetpoint < 0 || spaSetpoint > 100)
            throw new IllegalArgumentException(
                    "Chlorinator setpoint(s) out of range: " + poolSetpoint + ", " + spaSetpoint);
        if (superChlorHours < 0 || superChlorHours > MAX_SUPER_CHLOR_HOURS)
            throw new IllegalArgumentException(
                    "Super-chlorination hours out of range: " + superChlorHours);

        byte b0 = (byte) ((spaSetpoint << 1) | 0x01); // Bit 0 = 1 keeps IntelliChlor enabled
        byte b1 = (byte) poolSetpoint;
        byte b2 = (byte) (superChlorHours > 0 ? (superChlorHours | 0x80) : 0);
        return new byte[] { b0, b1, b2, 0, 0, 0, 0, 0, 0, 0 };
    }

    @Override public Class<StateChangeResponse> responseType() {
        return StateChangeResponse.class;
    }

    /** Returns a string representation of this message. */
    @Override public String toString() {
        return enabled
                ? String.format("Chlorinator configuration change request: Pool: %d%%, Spa: %d%%, Super-chlor: %dh",
                        poolSetpoint, spaSetpoint, superChlorHours)
                : "Chlorinator configuration change request: DISABLED";
    }
}
