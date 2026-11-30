package com.paganbit.telaio.introspection;

import org.jspecify.annotations.Nullable;

import java.time.temporal.Temporal;
import java.util.*;
import java.util.function.Predicate;

/**
 * Determines whether a class is a Java simple type.
 *
 * <p>Arrays, primitives, and enums are simple types, with the base types, the assignable types, and the
 * contributed types.</p>
 *
 * @author Marco Pagan
 * @since 1.0.0
 */
public class DefaultSimpleTypePredicate implements Predicate<Class<?>> {

    /**
     * Types matched by equality.
     */
    private static final Set<Class<?>> BASE_TYPES = Set.of(
        Boolean.class,
        Character.class,
        String.class,
        UUID.class,
        Optional.class
    );

    /**
     * Types matched by assignability.
     */
    private static final Set<Class<?>> ASSIGNABLE_TYPES = Set.of(
        Number.class,
        Enum.class,
        Date.class,
        Temporal.class,
        Collection.class,
        Map.class
    );

    /**
     * Contributed types, matched by equality.
     */
    private final Set<Class<?>> contributedTypes;

    /**
     * Creates a predicate recognizing only the built-in simple types.
     */
    public DefaultSimpleTypePredicate() {
        this(Set.of());
    }

    /**
     * Creates a predicate recognizing the built-in simple types plus the given contributed ones.
     *
     * @param contributedTypes additional types to classify as simple, matched by direct equality
     */
    public DefaultSimpleTypePredicate(Collection<Class<?>> contributedTypes) {
        this.contributedTypes = Set.copyOf(contributedTypes);
    }

    /**
     * Returns whether the given class is a Java simple type.
     *
     * @param clazz the class to test, or {@code null}
     * @return {@code true} for a simple type; {@code false} otherwise, and for {@code null}
     */
    @Override
    public boolean test(@Nullable Class<?> clazz) {
        if (clazz == null) {
            return false;
        }
        if (clazz.isArray() || clazz.isPrimitive() || clazz.isEnum() || BASE_TYPES.contains(clazz)
            || contributedTypes.contains(clazz)) {
            return true;
        }
        for (Class<?> assignableType : ASSIGNABLE_TYPES) {
            if (assignableType.isAssignableFrom(clazz)) {
                return true;
            }
        }
        return false;
    }
}
