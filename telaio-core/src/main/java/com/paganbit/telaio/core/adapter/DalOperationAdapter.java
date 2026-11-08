package com.paganbit.telaio.core.adapter;

import com.paganbit.telaio.core.exception.DalEntityNotFoundException;
import com.paganbit.telaio.core.exception.DalEntityValidationException;
import com.paganbit.telaio.core.exception.DalInvalidSortException;
import com.turkraft.springfilter.parser.node.FilterNode;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.Map;
import java.util.Optional;

/**
 * Exposes the CRUD operations of a DAL to a channel.
 *
 * <p>An instance is assembled for each (channel, DAL) pair and invoked by that channel. There is no DTO
 * layer: every result is the entity itself, or its role-filtered JSON projection when a cross-cutting
 * concern woven around the adapter (through {@link DalAdapterInterceptorProvider}) replaces it. That is
 * why results are typed {@code Object}: a channel serializes whatever comes back and never inspects
 * it.</p>
 *
 * <p>The operations keep the semantics of the {@link com.paganbit.telaio.core.Dal} contract, visibility
 * included, with one difference: a by-id read of a missing entity is a failure here, not an empty
 * result. Every operation therefore reports a missing or hidden entity the same way. The exceptions
 * named below are unchecked. The interceptors woven around the adapter may raise their own, such as
 * {@link com.paganbit.telaio.core.exception.DalOperationNotExposedException}.</p>
 *
 * @param <I> the entity identifier type
 * @author Marco Pagan
 * @since 1.0.0
 */
public interface DalOperationAdapter<I> {

    /**
     * Creates and persists a new entity from the given property values.
     *
     * @param input the entity's properties, keyed by property name
     * @return the persisted entity, or its projection
     * @throws DalEntityValidationException if the resulting entity fails validation
     */
    @DalOperation(DalOperationType.CREATE)
    Object create(Map<String, Object> input);

    /**
     * Reads a page of visible entities matching the given filter.
     *
     * @param filter   the filter to apply, or {@code null} to select every visible entity
     * @param pageable the page to read and the sort to apply
     * @return the matching entities, or their projections; empty when nothing matches
     * @throws DalInvalidSortException if a sort property is not a property of the entity
     */
    @DalOperation(DalOperationType.READ)
    Page<Object> read(@Nullable FilterNode filter, Pageable pageable);

    /**
     * Reads the entity with the given identifier.
     *
     * @param id the entity identifier
     * @return the entity, or its projection
     * @throws DalEntityNotFoundException if no visible entity has that identifier
     */
    @DalOperation(DalOperationType.READ_ONE)
    Object readOne(I id);

    /**
     * Applies the given property values to the entity with the given identifier, then persists it.
     *
     * @param id    the entity identifier
     * @param patch the properties to change, keyed by property name
     * @return the entity as it is after the update, or its projection; empty if it is no longer visible
     * afterward
     * @throws DalEntityNotFoundException   if no visible entity has that identifier
     * @throws DalEntityValidationException if the resulting entity fails validation
     */
    @DalOperation(DalOperationType.UPDATE)
    Optional<Object> update(I id, Map<String, Object> patch);

    /**
     * Deletes the entity with the given identifier.
     *
     * @param id the entity identifier
     * @throws DalEntityNotFoundException if no visible entity has that identifier
     */
    @DalOperation(DalOperationType.DELETE)
    void delete(I id);
}
