package com.paganbit.telaio.core.exception;

import org.springframework.validation.FieldError;

import java.util.List;

/**
 * Thrown when an entity fails validation.
 *
 * @author Marco Pagan
 * @since 1.0.0
 */
public class DalEntityValidationException extends RuntimeException {

    private final List<FieldError> errors;

    /**
     * Returns the validation errors.
     *
     * @return the field errors, one per violated constraint
     */
    public List<FieldError> getErrors() {
        return errors;
    }

    /**
     * Creates the exception.
     *
     * @param errors the field errors, one per violated constraint
     */
    public DalEntityValidationException(List<FieldError> errors) {
        this.errors = errors;
    }
}
