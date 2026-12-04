package us.bloch.pool.hardware;

import java.nio.charset.StandardCharsets;

import static us.bloch.pool.hardware.PentairBusCodes.ChlorinatorOperation.*;

/**
 * Response sent by the chlorinator to a {@link ChlorinatorModelQuery}, reporting its version byte
 * and ASCII model string (for example, {@code "Intellichlor--60"}).
 */
public class ChlorinatorModelResponse extends ChlorinatorMessage {
    /** Version byte reported by the chlorinator. */
    public final int version;

    /** Model name reported by the chlorinator (e.g., {@code "Intellichlor--60"}). */
    public final String model;

    ChlorinatorModelResponse(byte dst, byte cmd, byte[] data) {
        super(dst, cmd, data);
        assert cmd == MDL_RSP;
        if (data.length < 2)
            throw new IllegalArgumentException("Expected at least 2 data bytes, got " + data.length);

        this.version = PentairBus.toInt(data[0]);
        this.model = new String(data, 1, data.length - 1, StandardCharsets.US_ASCII)
                .replace("\0", "").trim();
    }

    /** Returns a string representation of this message. */
    @Override public String toString() {
        return String.format("Model: %s (ver %d)", model, version);
    }
}
