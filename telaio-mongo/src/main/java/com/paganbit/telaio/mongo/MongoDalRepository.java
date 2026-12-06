package com.paganbit.telaio.mongo;

import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.data.repository.NoRepositoryBean;

/**
 * The repository of a Mongo DAL.
 *
 * <p>The DAL writes through it and reads through
 * {@link org.springframework.data.mongodb.core.MongoOperations MongoOperations}; overriding its read
 * methods has no effect on the DAL.</p>
 *
 * @param <E> the entity type
 * @param <I> the entity identifier type
 * @author Marco Pagan
 * @since 2.0.0
 */
@NoRepositoryBean
public interface MongoDalRepository<E, I> extends MongoRepository<E, I> {
}
