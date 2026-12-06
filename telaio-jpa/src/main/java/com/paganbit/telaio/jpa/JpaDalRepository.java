package com.paganbit.telaio.jpa;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.support.JpaRepositoryImplementation;
import org.springframework.data.repository.NoRepositoryBean;

/**
 * The repository of a JPA DAL.
 *
 * <p>The DAL reads through {@link #findOne(Specification)} and {@link #findAll(Specification, Pageable)}
 * only, with {@link Specification#unrestricted()} for an unfiltered list. Overriding those two methods
 * customizes every read.</p>
 *
 * @param <T> the entity type
 * @param <I> the entity identifier type
 * @author Marco Pagan
 * @since 1.0.0
 */
@NoRepositoryBean
public interface JpaDalRepository<T, I> extends JpaRepositoryImplementation<T, I> {
}
