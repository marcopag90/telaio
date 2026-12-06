package com.paganbit.telaio.core.validation;

import com.paganbit.telaio.core.exception.DalEntityValidationException;

/**
 * Validates entities.
 *
 * @author Marco Pagan
 * @since 2.0.0
 */
public interface DalValidator {

    /**
     * Validates the target as an instance of the given type.
     *
     * @param target the entity to validate
     * @param type   the entity type whose constraints apply
     * @throws DalEntityValidationException if the entity violates a constraint
     */
    void validate(Object target, Class<?> type) throws DalEntityValidationException;
}
