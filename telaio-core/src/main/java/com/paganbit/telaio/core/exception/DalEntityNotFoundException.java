package com.paganbit.telaio.core.exception;

import org.springframework.util.StringUtils;

/**
 * Thrown when no entity has the requested identifier.
 *
 * @author Marco Pagan
 * @since 1.0.0
 */
public class DalEntityNotFoundException extends RuntimeException {

    /**
     * Creates the exception.
     *
     * @param entityClass the entity type that was looked up
     * @param id          the identifier that matched no entity
     */
    public DalEntityNotFoundException(Class<?> entityClass, Object id) {
        super(generateMessage(entityClass.getSimpleName(), id));
    }

    static String generateMessage(String entity, Object id) {
        return StringUtils.capitalize("%s was not found for id: [%s]".formatted(entity, id));
    }
}
