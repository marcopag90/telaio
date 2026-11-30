package com.paganbit.telaio.rest.client.exception;

/**
 * Thrown when the identifier of a request cannot be encoded before it is sent; no request reached the server.
 *
 * @author Marco Pagan
 * @since 1.1.0
 */
public class DalClientEncodingException extends DalClientException {

    /**
     * Creates the exception.
     *
     * @param message the message
     * @param cause   the cause
     */
    public DalClientEncodingException(String message, Throwable cause) {
        super(message, cause);
    }
}
