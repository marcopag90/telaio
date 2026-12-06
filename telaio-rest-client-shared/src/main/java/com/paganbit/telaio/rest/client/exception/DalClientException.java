package com.paganbit.telaio.rest.client.exception;

import org.jspecify.annotations.Nullable;

/**
 * The root of the client exceptions.
 *
 * @author Marco Pagan
 * @since 1.1.0
 */
public abstract class DalClientException extends RuntimeException {

    /**
     * Creates the exception.
     *
     * @param message the message
     */
    protected DalClientException(String message) {
        super(message);
    }

    /**
     * Creates the exception.
     *
     * @param message the message
     * @param cause   the cause, or {@code null}
     */
    protected DalClientException(String message, @Nullable Throwable cause) {
        super(message, cause);
    }
}
