package com.paganbit.telaio.jpa.specification;

import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.metamodel.Attribute;
import jakarta.persistence.metamodel.EntityType;
import jakarta.persistence.metamodel.SingularAttribute;
import org.jspecify.annotations.Nullable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.util.ReflectionUtils;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Objects;

/**
 * A {@link Specification} matching an entity by its primary key, simple or composite.
 *
 * @param <E> the entity type
 * @author Marco Pagan
 * @since 1.0.0
 */
public class ByIdSpecification<E> implements Specification<E> {

    private final transient EntityType<E> entityType;
    private final transient Object id;

    /**
     * Creates the specification.
     *
     * @param entityType the metamodel type of the entity
     * @param id         the id to match
     */
    public ByIdSpecification(EntityType<E> entityType, Object id) {
        this.entityType = entityType;
        this.id = id;
    }

    @SuppressWarnings("squid:S3011")
    @Override
    public Predicate toPredicate(
        Root<E> root,
        @Nullable CriteriaQuery<?> query,
        CriteriaBuilder criteriaBuilder
    ) {
        if (entityType.hasSingleIdAttribute()) {
            Class<?> idClass = entityType.getIdType().getJavaType();
            SingularAttribute<? super E, ?> idAttribute = entityType.getId(idClass);
            return criteriaBuilder.equal(root.get(idAttribute.getName()), id);
        }
        Class<?> idClass = id.getClass();
        final var attributes = entityType.getIdClassAttributes();
        final var predicates = new ArrayList<Predicate>();
        for (Attribute<? super E, ?> attribute : attributes) {
            String name = attribute.getName();
            Field field = ReflectionUtils.findField(idClass, name);
            Objects.requireNonNull(field, "Field not found id ID class: " + name);
            field.setAccessible(true);
            Object value;
            value = valueFromField(field);
            predicates.add(criteriaBuilder.equal(root.get(name), value));
        }
        return criteriaBuilder.and(predicates.toArray(Predicate[]::new));
    }

    /**
     * Returns the value of a field of the composite id.
     *
     * @param field the field, made accessible
     * @return the value
     * @throws ByIdSpecificationException when the field cannot be read
     */
    protected Object valueFromField(Field field) {
        try {
            return field.get(id);
        } catch (IllegalAccessException e) {
            throw new ByIdSpecificationException("Failed to access field: " + field.getName(), e);
        }
    }

    /**
     * Thrown when a field of the composite id cannot be read.
     */
    static class ByIdSpecificationException extends RuntimeException {

        /**
         * Creates the exception.
         *
         * @param message the message
         * @param cause   the cause
         */
        public ByIdSpecificationException(String message, Throwable cause) {
            super(message, cause);
        }
    }
}
