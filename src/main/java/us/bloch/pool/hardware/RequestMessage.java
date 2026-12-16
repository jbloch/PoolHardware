/*
 * Copyright (c) 2016-2026 Joshua Bloch
 * SPDX-License-Identifier: MIT
 */

package us.bloch.pool.hardware;

/**
 * A request message for the Pentair RS-485 bus that elicits a response of type {@code T}.
 * Implementations are subclasses of {@link Message} (either {@link StandardMessage} or
 * {@link Chlorinator.Message}).
 *
 * @param <T> the type of response message elicited by this request
 */
public interface RequestMessage<T extends Message> {
    /** {@return the class of the response message elicited by this request} */
    Class<T> responseType();
}
