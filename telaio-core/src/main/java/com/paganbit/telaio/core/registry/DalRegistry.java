package com.paganbit.telaio.core.registry;

import com.paganbit.telaio.core.Dal;
import com.paganbit.telaio.core.exception.DalNotFoundException;

/**
 * Resolves DAL instances by name.
 *
 * @author Marco Pagan
 * @since 1.0.0
 */
@SuppressWarnings("squid:S1452")
public interface DalRegistry {

    /**
     * Returns the DAL registered under the given name.
     *
     * @param name the registration name of the DAL
     * @return the DAL
     * @throws DalNotFoundException if no DAL is registered under that name
     */
    Dal<?, ?> getServiceByName(String name);

}
