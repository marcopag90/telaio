package com.paganbit.telaio.core.registry;

/**
 * Registers DAL definitions.
 *
 * @author Marco Pagan
 * @since 1.0.0
 */
public interface DalRegistryWriter {

    /**
     * Registers a DAL definition under its name.
     *
     * @param definition the definition to register
     */
    void register(DalDefinitionEntry definition);
}
