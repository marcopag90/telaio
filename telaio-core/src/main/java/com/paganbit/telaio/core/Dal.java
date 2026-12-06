package com.paganbit.telaio.core;

import com.paganbit.telaio.core.adapter.DalOperation;
import com.paganbit.telaio.core.adapter.DalOperationType;
import com.paganbit.telaio.core.exception.DalEntityNotFoundException;
import com.paganbit.telaio.core.exception.DalEntityValidationException;
import com.paganbit.telaio.core.exception.DalInvalidFilterException;
import com.paganbit.telaio.core.exception.DalInvalidSortException;
import com.turkraft.springfilter.parser.node.FilterNode;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.Map;
import java.util.Optional;

/**
 * The CRUD contract of a DAL (Data Access Layer) over one entity type.
 *
 * <p>The property maps of {@link #create} and {@link #update} are the payload before binding, keyed by JSON
 * field name. The DAL converts each value to the declared type of its property, once, when it binds the map to
 * the entity.</p>
 *
 * @param <E> the entity type
 * @param <I> the entity identifier type
 * @author Marco Pagan
 * @since 1.0.0
 */
public interface Dal<E, I> extends DalMetadata<E, I> {

    /**
     * Creates and persists a new entity from the given property values.
     *
     * @param properties the properties of the entity, keyed by JSON field name
     * @return the persisted entity, including any value assigned on insert
     * @throws DalEntityValidationException if the resulting entity fails validation
     */
    @DalOperation(DalOperationType.CREATE)
    E create(Map<String, Object> properties);

    /**
     * Reads a page of entities matching the given filter.
     *
     * @param filter   the filter to apply, or {@code null} for no filter
     * @param pageable the page to read and the sort to apply; when unsorted, the implementation
     *                 supplies a deterministic order
     * @return the matching entities, never {@code null}; empty when nothing matches
     * @throws DalInvalidFilterException if the filter cannot be applied to the entity
     * @throws DalInvalidSortException if a sort property is not a property of the entity
     */
    @DalOperation(DalOperationType.READ)
    Page<E> read(@Nullable FilterNode filter, Pageable pageable);

    /**
     * Reads the entity with the given identifier.
     *
     * @param id the entity identifier
     * @return the entity, or empty if no entity has that identifier
     */
    @DalOperation(DalOperationType.READ_ONE)
    Optional<E> readOne(I id);

    /**
     * Applies the given property values to the entity with the given identifier, then persists it.
     *
     * <p>This is a partial update: only the properties present in the map change, while the others
     * keep their current values. Validation applies to the whole resulting entity, not only to the
     * properties sent.</p>
     *
     * @param id         the entity identifier
     * @param properties the properties to change, keyed by JSON field name
     * @return the entity as it is after the update, or empty if it cannot be read back afterward
     * @throws DalEntityNotFoundException   if no entity has that identifier
     * @throws DalEntityValidationException if the resulting entity fails validation
     */
    @DalOperation(DalOperationType.UPDATE)
    Optional<E> update(I id, Map<String, Object> properties);

    /**
     * Deletes the entity with the given identifier.
     *
     * @param id the entity identifier
     * @throws DalEntityNotFoundException if no entity has that identifier
     */
    @DalOperation(DalOperationType.DELETE)
    void delete(I id);
}
