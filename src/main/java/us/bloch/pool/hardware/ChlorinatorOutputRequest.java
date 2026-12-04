package us.bloch.pool.hardware;

import static us.bloch.pool.hardware.PentairBusCodes.ChlorinatorOperation.*;
import static us.bloch.pool.hardware.PentairBusCodes.Station.*;

/**
 * Command sent from the pool controller to the chlorinator specifying the desired sanitizer output
 * percentage ({@code 0–100}), or {@link #BOOST} ({@code 101}) for super-chlorination. Elicits a
 * {@link ChlorinatorStatus} response.
 */
public class ChlorinatorOutputRequest extends ChlorinatorMessage
        implements RequestMessage<ChlorinatorStatus> {
    /** Special output value requesting super-chlorination (boost) mode ({@code 101}). */
    public static final int BOOST = 101;

    /** Requested output percentage in {@code [0, 100]}, or {@link #BOOST} ({@code 101}). */
    public final int outputPercent;

    ChlorinatorOutputRequest(byte dst, byte cmd, byte[] data) {
        super(dst, cmd, data);
        assert cmd == OUT_REQ;
        if (data.length < 1)
            throw new IllegalArgumentException("Expected at least 1 data byte, got " + data.length);

        this.outputPercent = PentairBus.toInt(data[0]);
    }

    /**
     * Creates an output request targeting chlorinator #1 with the specified output percentage.
     *
     * @param outputPercent desired output percentage in {@code [0, 100]}, or {@link #BOOST}
     *        ({@code 101}) for super-chlorination
     * @throws IllegalArgumentException if {@code outputPercent} is negative or greater than
     *         {@link #BOOST}
     */
    public ChlorinatorOutputRequest(int outputPercent) {
        this(CHL, OUT_REQ, encodePayload(outputPercent));
    }

    private static byte[] encodePayload(int outputPercent) {
        if (outputPercent < 0 || outputPercent > BOOST)
            throw new IllegalArgumentException(
                    "Chlorinator output percent out of range: " + outputPercent);
        return new byte[] { (byte) outputPercent };
    }

    /** Returns {@code true} if this request commands super-chlorination (boost) mode. */
    public boolean isBoost() {
        return outputPercent == BOOST;
    }

    @Override public Class<ChlorinatorStatus> responseType() {
        return ChlorinatorStatus.class;
    }

    /** Returns a string representation of this message. */
    @Override public String toString() {
        return isBoost()
                ? "Chlorinator output request: BOOST"
                : String.format("Chlorinator output request: %d%%", outputPercent);
    }
}
