package com.paganbit.telaio.core.exception;

/**
 * Thrown when a well-formed filter cannot be applied to the target entity: it references a field the
 * entity does not have, or that the current principal cannot read, or it uses a function the backend
 * does not support.
 *
 * <p>The message may name the offending field, never a literal value.</p>
 *
 * @author Marco Pagan
 * @since 2.0.0
 */
public class DalInvalidFilterException extends RuntimeException {

    /**
     * Creates the exception.
     *
     * @param message the reason the filter was rejected
     */
    public DalInvalidFilterException(String message) {
        super(message);
    }

    /**
     * Creates the exception with its cause.
     *
     * @param message the reason the filter was rejected
     * @param cause   the underlying failure
     */
    public DalInvalidFilterException(String message, Throwable cause) {
        super(message, cause);
    }

    /**
     * Creates the exception for a filter field that cannot be resolved on the target entity.
     *
     * @param segment the path segment that could not be resolved
     * @param path    the complete field path as written in the filter
     * @return the exception to throw
     */
    public static DalInvalidFilterException unknownField(String segment, String path) {
        return new DalInvalidFilterException(
            "Unknown filter field '%s' in '%s'".formatted(segment, path));
    }
}
