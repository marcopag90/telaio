package com.paganbit.telaio.core.exception;

/**
 * Thrown when a sort cannot be applied to the target entity: it references a property the entity does
 * not have, or that the current principal cannot read, or one the backend cannot order by.
 *
 * <p>The message may name the offending property, never a literal value.</p>
 *
 * @author Marco Pagan
 * @since 2.0.0
 */
public class DalInvalidSortException extends RuntimeException {

    /**
     * Creates the exception.
     *
     * @param message the reason the sort was rejected
     */
    public DalInvalidSortException(String message) {
        super(message);
    }

    /**
     * Creates the exception with its cause.
     *
     * @param message the reason the sort was rejected
     * @param cause   the underlying failure
     */
    public DalInvalidSortException(String message, Throwable cause) {
        super(message, cause);
    }

    /**
     * Creates the exception for a sort property that cannot be resolved on the target entity.
     *
     * @param segment the path segment that could not be resolved
     * @param path    the complete property path as written in the sort
     * @return the exception to throw
     */
    public static DalInvalidSortException unknownProperty(String segment, String path) {
        return new DalInvalidSortException(
            "Unknown sort property '%s' in '%s'".formatted(segment, path));
    }

    /**
     * Creates the exception for a property the backend cannot order by.
     *
     * @param path the complete property path as written in the sort
     * @return the exception to throw
     */
    public static DalInvalidSortException notSortable(String path) {
        return new DalInvalidSortException(
            "Sort property '%s' is not sortable".formatted(path));
    }
}
