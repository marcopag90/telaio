package com.paganbit.telaio.introspection;

import java.io.Serializable;
import java.util.function.Function;

/**
 * Serializable {@link Function} to a property accessor.
 *
 * @param <T> the type that declares the property
 * @param <R> the property type
 * @author Marco Pagan
 * @since 1.0.0
 */
@FunctionalInterface
public interface PropertyRef<T, R> extends Function<T, R>, Serializable {
}
