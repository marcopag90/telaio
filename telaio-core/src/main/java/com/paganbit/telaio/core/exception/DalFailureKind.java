package com.paganbit.telaio.core.exception;

import org.springframework.dao.OptimisticLockingFailureException;

import java.util.List;

/**
 * Classifies a failure raised by a {@link com.paganbit.telaio.core.Dal} operation as a client fault,
 * or a server error.
 *
 * @author Marco Pagan
 * @since 1.0.0
 */
public enum DalFailureKind {

    /**
     * The entity failed validation ({@link DalEntityValidationException}), or the filter
     * ({@link DalInvalidFilterException}) or the sort ({@link DalInvalidSortException}) cannot be
     * applied.
     */
    VALIDATION,

    /**
     * The target entity does not exist ({@link DalEntityNotFoundException}).
     */
    NOT_FOUND,

    /**
     * A versioned entity was modified concurrently ({@link OptimisticLockingFailureException}).
     */
    CONFLICT,

    /**
     * Any other failure.
     */
    SERVER_ERROR;

    /**
     * The client-fault types (subclasses included) classified as {@link #VALIDATION}.
     */
    private static final List<Class<? extends Throwable>> VALIDATION_FAILURES = List.of(
        DalEntityValidationException.class,
        DalInvalidFilterException.class,
        DalInvalidSortException.class
    );

    /**
     * Resolves the kind of the given failure.
     *
     * @param failure the failure raised by a DAL operation
     * @return the matching kind, {@link #SERVER_ERROR} when the failure is none of the
     * recognized client faults
     */
    public static DalFailureKind of(Throwable failure) {
        if (VALIDATION_FAILURES.stream().anyMatch(type -> type.isInstance(failure))) {
            return VALIDATION;
        }
        if (failure instanceof DalEntityNotFoundException) {
            return NOT_FOUND;
        }
        if (failure instanceof OptimisticLockingFailureException) {
            return CONFLICT;
        }
        return SERVER_ERROR;
    }

    /**
     * Returns whether this kind is a client fault.
     *
     * @return {@code true} for every kind except {@link #SERVER_ERROR}
     */
    public boolean isClientFault() {
        return this != SERVER_ERROR;
    }
}
