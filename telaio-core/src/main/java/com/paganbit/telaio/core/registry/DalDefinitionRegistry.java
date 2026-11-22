package com.paganbit.telaio.core.registry;

import com.paganbit.telaio.core.exception.DalNotFoundException;

import java.util.Collection;

/**
 * Resolves DAL definitions by name.
 *
 * @author Marco Pagan
 * @since 1.0.0
 */
public interface DalDefinitionRegistry {

    /**
     * Returns the definition registered under the given name.
     *
     * @param name the registration name of the DAL
     * @return the definition
     * @throws DalNotFoundException if no definition is registered under that name
     */
    DalDefinitionEntry getDefinitionByName(String name);

    /**
     * Returns every registered definition.
     *
     * @return an unmodifiable collection of the definitions; empty when none is registered
     */
    Collection<DalDefinitionEntry> getAllDefinitions();
}