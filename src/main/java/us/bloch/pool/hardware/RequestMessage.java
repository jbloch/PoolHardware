package us.bloch.pool.hardware;

import java.util.Objects;

/**
 * A request message for the Pentair system bus that elicits a response of type {@code T}.
 *
 * @param <T> the type of response message elicited by this request
 */
public abstract class RequestMessage<T extends Message> extends Message {
    /** The class of the response message elicited by this request. */
    private final Class<T> responseType;

    /**
     * Creates a request message with the specified contents. Note that the data array is included
     * in the message directly; it is not copied.
     *
     * @param proto the protocol of this message (0x01 except for pump messages, for which 0x00)
     * @param dst the destination ID of this message
     * @param src the source ID of this message
     * @param cmd the command code of this message
     * @param data the data of this message
     * @param responseType the class of the response message elicited by this request
     * @throws NullPointerException if data or responseType is null
     * @throws IllegalArgumentException if data is longer than 255 bytes
     */
    RequestMessage(byte proto, byte dst, byte src, byte cmd, byte[] data, Class<T> responseType) {
        super(proto, dst, src, cmd, data);
        this.responseType = Objects.requireNonNull(responseType, "Response type must not be null.");
    }

    /** Returns the class of the response message elicited by this request. */
    public final Class<T> responseType() {
        return responseType;
    }
}
