package com.paganbit.telaio.rest.client.exception;

/**
 * Thrown on a {@code 2xx} response whose body is not in the shape of the DAL API v1.
 *
 * @author Marco Pagan
 * @since 1.1.0
 */
public class DalClientMalformedResponseException extends DalClientException {

    /**
     * Creates the exception.
     *
     * @param message the message
     */
    public DalClientMalformedResponseException(String message) {
        super(message);
    }

    /**
     * Creates the exception.
     *
     * @param message the message
     * @param cause   the cause
     */
    public DalClientMalformedResponseException(String message, Throwable cause) {
        super(message, cause);
    }
}
