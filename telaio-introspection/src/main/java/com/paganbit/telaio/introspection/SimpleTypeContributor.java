package com.paganbit.telaio.introspection;

import java.util.Collection;

/**
 * Contributes simple types to the {@link DefaultSimpleTypePredicate}.
 *
 * <p>A contributed type must convert to and from a plain string.</p>
 *
 * @author Marco Pagan
 * @since 2.0.0
 */
@FunctionalInterface
public interface SimpleTypeContributor {

    /**
     * Returns the types to classify as simple, matched by direct equality.
     *
     * @return the contributed simple types
     */
    Collection<Class<?>> simpleTypes();
}
