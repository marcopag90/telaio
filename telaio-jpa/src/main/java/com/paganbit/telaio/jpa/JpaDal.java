package com.paganbit.telaio.jpa;

import com.paganbit.telaio.core.AbstractDal;
import com.paganbit.telaio.jpa.sort.EntityDefaultSortResolver;
import com.paganbit.telaio.jpa.sort.JpaSortPropertyValidator;
import com.paganbit.telaio.jpa.specification.ByIdSpecification;
import com.turkraft.springfilter.converter.FilterSpecificationConverter;
import com.turkraft.springfilter.parser.node.FilterNode;
import jakarta.persistence.EntityManager;
import jakarta.persistence.metamodel.EntityType;
import org.jspecify.annotations.Nullable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;

import java.util.Objects;
import java.util.Optional;

/**
 * {@link com.paganbit.telaio.core.Dal Dal} over JPA: writes through a {@link JpaDalRepository}, reads
 * through {@link Specification}s.
 *
 * <p>The repository and the {@link EntityManager} are injected through the setters or given to the
 * two-argument constructor; the {@link FilterSpecificationConverter} is injected through its setter. The
 * default sort follows the primary key of the entity.</p>
 *
 * @param <E> the entity type
 * @param <I> the entity identifier type
 * @author Marco Pagan
 * @since 1.0.0
 */
public class JpaDal<E, I> extends AbstractDal<E, I> implements JpaDalMetadata<E, I> {

    /**
     * The repository of the writes; {@code null} only before injection.
     */
    protected @Nullable JpaDalRepository<E, I> repository;

    /**
     * The entity manager; {@code null} only before injection.
     */
    protected @Nullable EntityManager entityManager;

    /**
     * The metamodel type of the entity, resolved in {@link #afterPropertiesSet()}.
     */
    protected @Nullable EntityType<E> entityType;

    /**
     * The converter of the filters into specifications; {@code null} only before injection.
     */
    protected @Nullable FilterSpecificationConverter specificationConverter;

    /**
     * Creates a DAL whose collaborators are set through the setters.
     */
    protected JpaDal() {
    }

    /**
     * Creates a DAL with its repository and entity manager.
     *
     * @param repository    the repository of the writes
     * @param entityManager the entity manager
     */
    public JpaDal(JpaDalRepository<E, I> repository, EntityManager entityManager) {
        this.repository = repository;
        this.entityManager = entityManager;
    }

    @Override
    public void afterPropertiesSet() {
        super.afterPropertiesSet();
        Objects.requireNonNull(repository,
            "JpaDalRepository must be set before using the service; "
                + "no JpaDalRepository<" + getEntityClass().getSimpleName() + ", "
                + getIdClass().getSimpleName() + "> bean was injected");
        final EntityManager em =
            Objects.requireNonNull(entityManager, "EntityManager must be set before using the service");
        entityType = em.getMetamodel().entity(getEntityClass());
    }

    /**
     * Sets the repository of the writes.
     *
     * @param repository the repository
     */
    @Autowired
    public void setRepository(JpaDalRepository<E, I> repository) {
        Objects.requireNonNull(repository, "JpaDalRepository must not be null");
        this.repository = repository;
    }

    /**
     * Sets the entity manager.
     *
     * @param entityManager the entity manager
     */
    @Autowired
    public void setEntityManager(EntityManager entityManager) {
        Objects.requireNonNull(entityManager, "EntityManager must not be null");
        this.entityManager = entityManager;
    }

    /**
     * Sets the converter of the filters into specifications.
     *
     * @param specificationConverter the converter
     */
    @Autowired
    public void setSpecificationConverter(FilterSpecificationConverter specificationConverter) {
        Objects.requireNonNull(specificationConverter, "FilterSpecificationConverter must not be null");
        this.specificationConverter = specificationConverter;
    }

    @Override
    public JpaDalRepository<E, I> getRepository() {
        return Objects.requireNonNull(repository, "JpaDalRepository has not been initialized");
    }

    @Override
    public EntityType<E> getEntityType() {
        return Objects.requireNonNull(entityType, "EntityType has not been initialized");
    }

    private FilterSpecificationConverter specificationConverter() {
        return Objects.requireNonNull(
            specificationConverter, "FilterSpecificationConverter has not been initialized");
    }

    @Override
    protected Sort defaultSort() {
        return EntityDefaultSortResolver.resolve(getEntityType());
    }

    @Override
    protected void validateSortProperty(String property) {
        JpaSortPropertyValidator.validate(property, getEntityType());
    }

    @Override
    protected E executeCreate(E entity) {
        return getRepository().save(entity);
    }

    @Override
    protected Page<E> executeRead(@Nullable FilterNode filter, Pageable pageable) {
        Specification<E> specification = filter != null
            ? specificationConverter().convert(filter)
            : Specification.unrestricted();
        return getRepository().findAll(specification, pageable);
    }

    @Override
    protected Optional<E> executeReadOne(I id) {
        final var byIdSpecification = new ByIdSpecification<>(getEntityType(), id);
        final var readOneSpecification = combineWithDefaultSpecification(byIdSpecification);
        return getRepository().findOne(readOneSpecification);
    }

    @Override
    protected E executeUpdate(E entity) {
        return getRepository().save(entity);
    }

    @Override
    protected void executeDelete(E entity) {
        getRepository().delete(entity);
    }

    /**
     * Returns a specification combined with the default filter, or the same one without a default filter.
     *
     * @param specification the specification to combine
     * @return the combined specification
     */
    protected Specification<E> combineWithDefaultSpecification(Specification<E> specification) {
        Specification<E> defaultSpecification;
        final var defaultFilter = defaultFilter();
        if (defaultFilter != null) {
            defaultSpecification = specificationConverter().convert(defaultFilter);
            return specification.and(defaultSpecification);
        }
        return specification;
    }
}
