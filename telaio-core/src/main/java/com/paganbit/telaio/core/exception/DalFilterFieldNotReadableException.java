package com.paganbit.telaio.core.exception;

/**
 * Thrown when a filter references a field the current principal is not allowed to read.
 *
 * @author Marco Pagan
 * @since 2.0.0
 */
public class DalFilterFieldNotReadableException extends DalInvalidFilterException {

    /**
     * Creates the exception.
     *
     * @param path the field path as written in the filter
     */
    public DalFilterFieldNotReadableException(String path) {
        super("Filter field '%s' is not readable by the current principal".formatted(path));
    }
}
