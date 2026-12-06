package com.paganbit.telaio.core.adapter;

import com.paganbit.telaio.core.exception.*;
import com.turkraft.springfilter.parser.node.FilterNode;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.Map;
import java.util.Optional;

/**
 * Exposes the CRUD operations of a DAL to a channel.
 *
 * <p>One instance exists per (channel, DAL). Results are typed {@code Object}: each is the entity
 * itself, or the projection an interceptor returns in its place.</p>
 *
 * <p>The operations keep the semantics of the {@link com.paganbit.telaio.core.Dal} contract, with one
 * difference: a by-id read of a missing entity is a failure here, not an empty result. The exceptions
 * named below are unchecked; interceptors may raise their own, and an operation the DAL does not expose
 * on the channel raises {@link DalOperationNotExposedException}.</p>
 *
 * @param <I> the entity identifier type
 * @author Marco Pagan
 * @since 1.0.0
 */
public interface DalOperationAdapter<I> {

    /**
     * Creates and persists a new entity from the given property values.
     *
     * @param input the properties of the entity, keyed by JSON field name, before binding
     * @return the persisted entity, or its projection
     * @throws DalEntityValidationException if the resulting entity fails validation
     */
    @DalOperation(DalOperationType.CREATE)
    Object create(Map<String, Object> input);

    /**
     * Reads a page of entities matching the given filter.
     *
     * @param filter   the filter to apply, or {@code null} for no filter
     * @param pageable the page to read and the sort to apply
     * @return the matching entities, or their projections; empty when nothing matches
     * @throws DalInvalidFilterException if the filter cannot be applied to the entity
     * @throws DalInvalidSortException   if a sort property is not a property of the entity
     */
    @DalOperation(DalOperationType.READ)
    Page<Object> read(@Nullable FilterNode filter, Pageable pageable);

    /**
     * Reads the entity with the given identifier.
     *
     * @param id the entity identifier
     * @return the entity, or its projection
     * @throws DalEntityNotFoundException if no entity has that identifier
     */
    @DalOperation(DalOperationType.READ_ONE)
    Object readOne(I id);

    /**
     * Applies the given property values to the entity with the given identifier, then persists it.
     *
     * @param id    the entity identifier
     * @param patch the properties to change, keyed by JSON field name, before binding
     * @return the entity as it is after the update, or its projection; empty if it cannot be read back
     * afterward
     * @throws DalEntityNotFoundException   if no entity has that identifier
     * @throws DalEntityValidationException if the resulting entity fails validation
     */
    @DalOperation(DalOperationType.UPDATE)
    Optional<Object> update(I id, Map<String, Object> patch);

    /**
     * Deletes the entity with the given identifier.
     *
     * @param id the entity identifier
     * @throws DalEntityNotFoundException if no entity has that identifier
     */
    @DalOperation(DalOperationType.DELETE)
    void delete(I id);
}
