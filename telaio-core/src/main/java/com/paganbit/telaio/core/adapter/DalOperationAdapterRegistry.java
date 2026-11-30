package com.paganbit.telaio.core.adapter;

import com.paganbit.telaio.core.channel.DalChannel;
import com.paganbit.telaio.core.exception.DalNotFoundException;

/**
 * Holds the assembled {@link DalOperationAdapter} of each (channel, DAL) pair.
 *
 * <p>Populated at startup by the {@link DalOperationAdapterAssembler}. A channel resolves the adapter
 * of a DAL from here, under its own channel. An internal DAL, or one exposing no operation on a
 * channel, has no adapter on that channel.</p>
 *
 * @author Marco Pagan
 * @since 3.0.0
 */
public interface DalOperationAdapterRegistry {

    /**
     * Registers a pre-built adapter for the given channel and DAL name.
     *
     * @param channel the channel the adapter was assembled for
     * @param name    the name of the DAL
     * @param adapter the adapter to register
     */
    void register(DalChannel channel, String name, DalOperationAdapter<?> adapter);

    /**
     * Retrieves the adapter registered for the given channel and DAL name.
     *
     * @param channel the channel
     * @param name    the name of the DAL
     * @return the registered adapter
     * @throws DalNotFoundException if no adapter is registered for the given channel and name
     */
    DalOperationAdapter<Object> get(DalChannel channel, String name);
}
