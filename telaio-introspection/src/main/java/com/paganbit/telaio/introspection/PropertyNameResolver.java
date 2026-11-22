package com.paganbit.telaio.introspection;

import org.springframework.util.StringUtils;

import java.lang.invoke.SerializedLambda;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Resolves property names and paths from method references.
 *
 * @author Marco Pagan
 * @since 1.0.0
 */
public final class PropertyNameResolver {

    /**
     * Resolved names, keyed by the lambda class of each method-reference call site.
     */
    private static final Map<Class<?>, String> CACHE = new ConcurrentHashMap<>();

    private PropertyNameResolver() {
    }

    /**
     * Resolves the property name of a method reference such as {@code User::getEmail}, stripping a
     * {@code get} or {@code is} prefix.
     *
     * @param ref the method reference
     * @param <T> the type that declares the property
     * @param <R> the property type
     * @return the property name
     * @throws IllegalArgumentException if the serialized form of {@code ref} is not a method reference
     * @throws IllegalStateException    if {@code ref} has no serialized form
     */
    public static <T, R> String propertyName(PropertyRef<T, R> ref) {
        return CACHE.computeIfAbsent(ref.getClass(), c -> resolve(ref));
    }

    @SuppressWarnings("squid:S3011")
    private static <T, R> String resolve(PropertyRef<T, R> ref) {
        try {
            Method method = ref.getClass().getDeclaredMethod("writeReplace");
            method.setAccessible(true);
            Object serializedForm = method.invoke(ref);
            if (serializedForm instanceof SerializedLambda lambda) {
                String methodName = lambda.getImplMethodName();
                if (methodName.startsWith("get")) {
                    return StringUtils.uncapitalize(methodName.substring(3));
                } else if (methodName.startsWith("is")) {
                    return StringUtils.uncapitalize(methodName.substring(2));
                } else {
                    return methodName;
                }
            }
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Unable to resolve property name", e);
        }
        throw new IllegalArgumentException("Not a valid method reference");
    }

    /**
     * Joins property names into a dot-separated path.
     *
     * @param first  the first property name
     * @param nested the nested property names, in order
     * @return the path
     */
    public static String propertyPath(String first, String... nested) {
        StringBuilder builder = new StringBuilder(first);
        for (String segment : nested) {
            builder.append('.').append(segment);
        }
        return builder.toString();
    }

    /**
     * Builds a dot-separated property path from chained method references.
     *
     * @param <T> the type the next method reference applies to
     */
    public static class PropertyPathBuilder<T> {

        private final List<String> segments = new ArrayList<>();

        private PropertyPathBuilder(PropertyRef<T, ?> ref) {
            segments.add(propertyName(ref));
        }

        private PropertyPathBuilder(List<String> existing) {
            segments.addAll(existing);
        }

        /**
         * Starts a path with the given property.
         *
         * @param ref the method reference of the first property
         * @param <T> the type that declares it
         * @return a builder positioned on that property's type
         */
        public static <T> PropertyPathBuilder<T> of(PropertyRef<T, ?> ref) {
            return new PropertyPathBuilder<>(ref);
        }

        /**
         * Appends a nested property.
         *
         * @param ref the method reference of the nested property
         * @param <R> the type that declares it
         * @return a builder positioned on that property's type
         */
        public <R> PropertyPathBuilder<R> then(PropertyRef<R, ?> ref) {
            segments.add(propertyName(ref));
            return new PropertyPathBuilder<>(segments);
        }

        /**
         * Returns the path built so far.
         *
         * @return the dot-separated path
         */
        public String build() {
            return String.join(".", segments);
        }
    }
}
