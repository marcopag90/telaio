package com.paganbit.telaio.rest.client.exception;

/**
 * Thrown on an I/O failure; no response was received.
 *
 * @author Marco Pagan
 * @since 1.1.0
 */
public class DalClientTransportException extends DalClientException {

    /**
     * Creates the exception.
     *
     * @param message the message
     * @param cause   the cause
     */
    public DalClientTransportException(String message, Throwable cause) {
        super(message, cause);
    }
}
