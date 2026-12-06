package com.paganbit.telaio.core.registry;

import com.paganbit.telaio.core.Dal;

/**
 * Full access to the DAL registry: the read-only {@link DalCatalog}, adapter resolution, and
 * registration.
 *
 * @author Marco Pagan
 * @see Dal
 * @see DalCatalog
 * @see DalAdapterRegistry
 * @see DalRegistryWriter
 * @since 1.0.0
 */
public interface DalManager extends DalCatalog, DalAdapterRegistry, DalRegistryWriter {
}
