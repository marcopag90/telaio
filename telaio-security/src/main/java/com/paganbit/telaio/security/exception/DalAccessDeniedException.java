package com.paganbit.telaio.security.exception;

import org.springframework.security.access.AccessDeniedException;

/**
 * Thrown when a DAL operation is not authorized by the
 * {@link com.paganbit.telaio.security.adapter.DalAuthAdapter}.
 *
 * @author Marco Pagan
 * @since 1.0.0
 */
public class DalAccessDeniedException extends AccessDeniedException {

    /**
     * Creates the exception.
     *
     * @param msg the denial message
     */
    public DalAccessDeniedException(String msg) {
        super(msg);
    }

    /**
     * Creates the exception with its cause.
     *
     * @param msg   the denial message
     * @param cause the underlying failure
     */
    public DalAccessDeniedException(String msg, Throwable cause) {
        super(msg, cause);
    }
}
