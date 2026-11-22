package com.paganbit.telaio.core.registry;

/**
 * Resolves adapter beans by class.
 *
 * @author Marco Pagan
 * @since 1.0.0
 */
public interface DalAdapterRegistry {

    /**
     * Returns the adapter bean of the given class.
     *
     * @param <T>          the adapter contract type
     * @param adapterClass the class of the adapter to resolve
     * @return the adapter bean, never {@code null}
     * @throws IllegalStateException if no bean of that class exists
     */
    <T> T getAdapter(Class<? extends T> adapterClass);
}
