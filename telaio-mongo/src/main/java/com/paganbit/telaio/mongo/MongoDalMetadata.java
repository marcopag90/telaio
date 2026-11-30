package com.paganbit.telaio.mongo;

import com.paganbit.telaio.core.DalMetadata;
import org.springframework.data.mongodb.core.mapping.MongoPersistentEntity;

/**
 * The {@link DalMetadata} of a Mongo DAL: its repository and the mapping metadata of its entity.
 *
 * @param <E> the entity type
 * @param <I> the entity identifier type
 * @author Marco Pagan
 * @since 2.0.0
 */
public interface MongoDalMetadata<E, I> extends DalMetadata<E, I> {

    /**
     * Returns the repository of the entity.
     *
     * @return the repository
     */
    MongoDalRepository<E, I> getRepository();

    /**
     * Returns the mapping metadata of the entity.
     *
     * @return the persistent entity
     */
    MongoPersistentEntity<E> getPersistentEntity();
}
