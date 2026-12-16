/*
 * Copyright (c) 2016-2026 Joshua Bloch
 * SPDX-License-Identifier: MIT
 */

package us.bloch.pool.hardware;

/**
 * A message from or for the Pentair RS-485 bus. The bus carries two distinct framing formats,
 * represented by the two permitted subclasses: {@link StandardMessage} (used by controllers,
 * pumps, remotes, and most peripherals) and {@link Chlorinator.Message} (used by salt chlorine
 * generators such as the IntelliChlor and iChlor).
 */
public abstract sealed class Message permits StandardMessage, Chlorinator.Message {
    /** The destination ID of this message. */
    public final byte dst;

    /** The command code of this message. */
    public final byte cmd;

    /** The data of this message. */
    public final byte[] data;

    /**
     * Creates a message with the specified contents. Note that the data array is included in the
     * message directly; it is not copied.
     *
     * @param dst the destination ID of this message
     * @param cmd the command code of this message
     * @param data the data of this message
     * @throws NullPointerException if data is null
     */
    Message(byte dst, byte cmd, byte[] data) {
        if (data == null)
            throw new NullPointerException("Data must not be null.");

        this.dst = dst;
        this.cmd = cmd;
        this.data = data;
    }

    /** Returns the complete wire-level representation of this message, including framing and checksum. */
    abstract byte[] toWireBytes();

    /**
     * Returns {@code true} if {@code response} (already verified to be an instance of the
     * request's {@link RequestMessage#responseType()}) correlates with this request.
     */
    boolean matchesResponse(Message response) {
        return true;
    }
}
