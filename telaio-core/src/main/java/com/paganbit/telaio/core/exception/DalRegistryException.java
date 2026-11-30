package com.paganbit.telaio.core.exception;

/**
 * Thrown when a DAL registry operation fails.
 *
 * @author Marco Pagan
 * @since 1.0.0
 */
public class DalRegistryException extends RuntimeException {

    /**
     * Creates the exception.
     *
     * @param message the reason the registry operation failed
     */
    public DalRegistryException(String message) {
        super(message);
    }

    /**
     * Creates the exception with its cause.
     *
     * @param message the reason the registry operation failed
     * @param cause   the underlying failure
     */
    public DalRegistryException(String message, Throwable cause) {
        super(message, cause);
    }
}
