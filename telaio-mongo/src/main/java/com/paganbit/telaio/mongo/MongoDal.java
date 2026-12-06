package com.paganbit.telaio.mongo;

import com.paganbit.telaio.core.AbstractDal;
import com.paganbit.telaio.mongo.sort.EntityDefaultSortResolver;
import com.paganbit.telaio.mongo.sort.MongoSortPropertyValidator;
import com.turkraft.springfilter.converter.FilterQueryConverter;
import com.turkraft.springfilter.parser.node.FilterNode;
import org.bson.Document;
import org.jspecify.annotations.Nullable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoOperations;
import org.springframework.data.mongodb.core.mapping.MongoPersistentEntity;
import org.springframework.data.mongodb.core.query.BasicQuery;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.support.PageableExecutionUtils;
import org.springframework.transaction.PlatformTransactionManager;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * {@link com.paganbit.telaio.core.Dal Dal} over MongoDB: writes through a {@link MongoDalRepository}, reads
 * through {@link Query}s on {@link MongoOperations}.
 *
 * <p>The repository and the {@link MongoOperations} are injected through the setters or given to the
 * two-argument constructor; the {@link FilterQueryConverter} is injected through its setter. The transaction
 * manager is the bean
 * named {@link #TRANSACTION_MANAGER_BEAN_NAME}. The default sort follows the id property. Ids are
 * {@code String} or {@code ObjectId}.</p>
 *
 * @param <E> the entity type
 * @param <I> the entity identifier type
 * @author Marco Pagan
 * @since 2.0.0
 */
public class MongoDal<E, I> extends AbstractDal<E, I> implements MongoDalMetadata<E, I> {

    /**
     * The name of the {@link PlatformTransactionManager} bean of the Mongo DALs.
     */
    public static final String TRANSACTION_MANAGER_BEAN_NAME = "telaioMongoTransactionManager";

    private static final String RAW_ID_FIELD = "_id";

    /**
     * The repository of the writes; {@code null} only before injection.
     */
    protected @Nullable MongoDalRepository<E, I> repository;

    /**
     * The template of the reads; {@code null} only before injection.
     */
    protected @Nullable MongoOperations mongoOperations;

    /**
     * The mapping metadata of the entity, resolved in {@link #afterPropertiesSet()}.
     */
    protected @Nullable MongoPersistentEntity<E> persistentEntity;

    /**
     * The converter of the filters into queries; {@code null} only before injection.
     */
    protected @Nullable FilterQueryConverter queryConverter;

    /**
     * The validator of the sort properties, built in {@link #afterPropertiesSet()}.
     */
    protected @Nullable MongoSortPropertyValidator sortPropertyValidator;

    /**
     * Creates a DAL whose collaborators are set through the setters.
     */
    protected MongoDal() {
    }

    /**
     * Creates a DAL with its repository and template.
     *
     * @param repository      the repository of the writes
     * @param mongoOperations the template of the reads
     */
    public MongoDal(MongoDalRepository<E, I> repository, MongoOperations mongoOperations) {
        this.repository = repository;
        this.mongoOperations = mongoOperations;
    }

    @Override
    public void afterPropertiesSet() {
        super.afterPropertiesSet();
        Objects.requireNonNull(repository,
            "MongoDalRepository must be set before using the service; "
                + "no MongoDalRepository<" + getEntityClass().getSimpleName() + ", "
                + getIdClass().getSimpleName() + "> bean was injected");
        final MongoOperations ops =
            Objects.requireNonNull(mongoOperations, "MongoOperations must be set before using the service");
        persistentEntity = resolvePersistentEntity(ops);
        sortPropertyValidator = new MongoSortPropertyValidator(ops.getConverter().getMappingContext());
    }

    @SuppressWarnings("unchecked")
    private MongoPersistentEntity<E> resolvePersistentEntity(MongoOperations ops) {
        return (MongoPersistentEntity<E>) ops.getConverter()
            .getMappingContext()
            .getRequiredPersistentEntity(getEntityClass());
    }

    /**
     * Sets the repository of the writes.
     *
     * @param repository the repository
     */
    @Autowired
    public void setRepository(MongoDalRepository<E, I> repository) {
        Objects.requireNonNull(repository, "MongoDalRepository must not be null");
        this.repository = repository;
    }

    /**
     * Sets the template of the reads.
     *
     * @param mongoOperations the template
     */
    @Autowired
    public void setMongoOperations(MongoOperations mongoOperations) {
        Objects.requireNonNull(mongoOperations, "MongoOperations must not be null");
        this.mongoOperations = mongoOperations;
    }

    /**
     * Sets the converter of the filters into queries.
     *
     * @param queryConverter the converter
     */
    @Autowired
    public void setQueryConverter(FilterQueryConverter queryConverter) {
        Objects.requireNonNull(queryConverter, "FilterQueryConverter must not be null");
        this.queryConverter = queryConverter;
    }

    /**
     * Sets the transaction manager: the bean named {@link #TRANSACTION_MANAGER_BEAN_NAME}.
     *
     * @param transactionManager the transaction manager
     */
    @Override
    @Autowired
    public void setTransactionManager(
        @Qualifier(TRANSACTION_MANAGER_BEAN_NAME)
        PlatformTransactionManager transactionManager
    ) {
        super.setTransactionManager(transactionManager);
    }

    @Override
    public MongoDalRepository<E, I> getRepository() {
        return Objects.requireNonNull(repository, "MongoDalRepository has not been initialized");
    }

    @Override
    public MongoPersistentEntity<E> getPersistentEntity() {
        return Objects.requireNonNull(persistentEntity, "MongoPersistentEntity has not been initialized");
    }

    private MongoOperations mongoOperations() {
        return Objects.requireNonNull(mongoOperations, "MongoOperations has not been initialized");
    }

    private FilterQueryConverter queryConverter() {
        return Objects.requireNonNull(queryConverter, "FilterQueryConverter has not been initialized");
    }

    @Override
    protected Sort defaultSort() {
        return EntityDefaultSortResolver.resolve(getPersistentEntity());
    }

    @Override
    protected void validateSortProperty(String property) {
        Objects.requireNonNull(sortPropertyValidator, "MongoSortPropertyValidator has not been initialized")
            .validate(property, getEntityClass());
    }

    @Override
    protected E executeCreate(E entity) {
        return getRepository().save(entity);
    }

    @Override
    protected Page<E> executeRead(@Nullable FilterNode filter, Pageable pageable) {
        Query query = filter != null
            ? queryConverter().convert(filter, getEntityClass())
            : new Query();
        List<E> content = mongoOperations().find(Query.of(query).with(pageable), getEntityClass());
        return PageableExecutionUtils.getPage(content, pageable,
            () -> mongoOperations().count(Query.of(query).limit(-1).skip(-1), getEntityClass()));
    }

    @Override
    protected Optional<E> executeReadOne(I id) {
        final var byIdQuery = new Query(Criteria.where(RAW_ID_FIELD).is(id));
        final var readOneQuery = combineWithDefaultQuery(byIdQuery);
        return Optional.ofNullable(mongoOperations().findOne(readOneQuery, getEntityClass()));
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
     * Returns a query combined with the default filter in a top-level {@code $and}, or the same one without
     * a default filter. Only the criteria are combined.
     *
     * @param query the query to combine
     * @return the combined query
     */
    protected Query combineWithDefaultQuery(Query query) {
        final var defaultFilter = defaultFilter();
        if (defaultFilter == null) {
            return query;
        }
        Query defaultQuery = queryConverter().convert(defaultFilter, getEntityClass());
        // $expr sub-documents are only legal at top level or inside a top-level $and.
        final var andObject = List.of(query.getQueryObject(), defaultQuery.getQueryObject());
        Document combined = new Document("$and", andObject);
        return new BasicQuery(combined);
    }
}
