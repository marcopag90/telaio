package com.paganbit.telaio.core.registry;

import com.paganbit.telaio.core.Dal;

/**
 * Identifies a registered DAL.
 *
 * @param name     the unique registration name of the DAL
 * @param dalClass the user-declared class of the {@link Dal} bean
 * @param internal whether the DAL is exposed on no channel
 * @author Marco Pagan
 * @since 1.0.0
 */
public record DalDefinitionEntry(
    String name,
    Class<? extends Dal<?, ?>> dalClass,
    boolean internal
) {

    /**
     * Creates a non-internal definition.
     *
     * @param name     the unique registration name of the DAL
     * @param dalClass the user-declared class of the {@link Dal} bean
     */
    public DalDefinitionEntry(String name, Class<? extends Dal<?, ?>> dalClass) {
        this(name, dalClass, false);
    }
}
