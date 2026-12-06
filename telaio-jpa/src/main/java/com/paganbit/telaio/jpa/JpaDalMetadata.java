package com.paganbit.telaio.jpa;

import com.paganbit.telaio.core.DalMetadata;
import jakarta.persistence.metamodel.EntityType;

/**
 * The {@link DalMetadata} of a JPA DAL: its repository and the metamodel type of its entity.
 *
 * @param <E> the entity type
 * @param <I> the entity identifier type
 * @author Marco Pagan
 * @since 1.0.0
 */
public interface JpaDalMetadata<E, I> extends DalMetadata<E, I> {

    /**
     * Returns the repository of the entity.
     *
     * @return the repository
     */
    JpaDalRepository<E, I> getRepository();

    /**
     * Returns the metamodel type of the entity.
     *
     * @return the entity type
     */
    EntityType<E> getEntityType();
}
