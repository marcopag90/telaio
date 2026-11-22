package com.paganbit.telaio.core.exception;

/**
 * Thrown when a sort references a property the current principal is not allowed to read.
 *
 * @author Marco Pagan
 * @since 2.0.0
 */
public class DalSortFieldNotReadableException extends DalInvalidSortException {

    /**
     * Creates the exception.
     *
     * @param path the property path as written in the sort
     */
    public DalSortFieldNotReadableException(String path) {
        super("Sort property '%s' is not readable by the current principal".formatted(path));
    }
}
