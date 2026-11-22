package com.paganbit.telaio.core.exception;

/**
 * Thrown when a DAL is incorrectly defined.
 *
 * @author Marco Pagan
 * @since 1.0.0
 */
public class DalDefinitionException extends RuntimeException {

    /**
     * Creates the exception.
     *
     * @param message the reason the definition is rejected
     */
    public DalDefinitionException(String message) {
        super(message);
    }

    /**
     * Creates the exception with its cause.
     *
     * @param message the reason the definition is rejected
     * @param cause   the underlying failure
     */
    public DalDefinitionException(String message, Throwable cause) {
        super(message, cause);
    }
}
