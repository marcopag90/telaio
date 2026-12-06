package com.paganbit.telaio.rest.contract;

/**
 * Thrown when an ID path segment cannot be encoded or decoded.
 *
 * @author Marco Pagan
 * @since 1.1.0
 */
public class DalIdCodecException extends RuntimeException {

    /**
     * Creates the exception with its cause.
     *
     * @param message the reason the segment was rejected
     * @param cause   the underlying failure
     */
    public DalIdCodecException(String message, Throwable cause) {
        super(message, cause);
    }
}
