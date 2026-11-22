package com.paganbit.telaio.core.registry;

/**
 * Read-only view of the DAL registry: resolves {@link com.paganbit.telaio.core.Dal} instances and their
 * {@link DalDefinitionEntry} by name.
 *
 * @author Marco Pagan
 * @see DalRegistry
 * @see DalDefinitionRegistry
 * @since 3.0.0
 */
public interface DalCatalog extends DalRegistry, DalDefinitionRegistry {
}
