package com.paganbit.telaio.rest.client.blocking;

import com.paganbit.telaio.rest.client.blocking.v1.DalClient;

/**
 * The entry point to one remote Telaio application: a typed {@link DalClient} per DAL.
 *
 * <p>Each accessor is pinned to one contract version; a new version adds an accessor. Implementations are
 * thread-safe. The interface is not meant to be implemented by applications.</p>
 *
 * @author Marco Pagan
 * @since 1.1.0
 */
public interface TelaioClient {

    /**
     * Returns the {@link DalClient} of a remote DAL.
     *
     * @param dalName    the name of the DAL
     * @param entityType the entity class
     * @param idType     the id class
     * @param <E>        the entity type
     * @param <I>        the id type
     * @return the client, immutable and thread-safe
     * @throws IllegalArgumentException when the DAL name is blank
     */
    <E, I> DalClient<E, I> dal(String dalName, Class<E> entityType, Class<I> idType);
}
