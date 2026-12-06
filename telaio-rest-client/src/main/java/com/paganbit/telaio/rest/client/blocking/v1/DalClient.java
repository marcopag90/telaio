package com.paganbit.telaio.rest.client.blocking.v1;

import com.paganbit.telaio.rest.client.DalPage;
import com.paganbit.telaio.rest.client.DalPageRequest;
import com.paganbit.telaio.rest.client.exception.DalClientNotFoundException;
import com.paganbit.telaio.rest.client.exception.DalClientOperationNotExposedException;
import com.turkraft.springfilter.parser.node.FilterNode;
import org.jspecify.annotations.Nullable;

import java.util.Map;
import java.util.Optional;

/**
 * A typed client of one remote DAL: the five operations of the DAL REST API v1. Instances are immutable
 * and thread-safe.
 *
 * <p>The payloads of {@code create} and {@code update} are JSON objects keyed by JSON field names; an
 * {@code update} payload is a merge patch. A {@link Map} payload keeps its {@code null} values at every
 * {@link Map} or collection level; any other object, nested or not, has its {@code null} fields dropped.</p>
 *
 * @param <E> the entity type
 * @param <I> the entity identifier type
 * @author Marco Pagan
 * @since 1.1.0
 */
public interface DalClient<E, I> {

    /**
     * Creates an entity.
     *
     * @param input the properties of the entity
     * @return the created entity
     */
    E create(Object input);

    /**
     * Reads a page of entities.
     *
     * @param filter      the filter expression, in Spring Filter syntax under JSON field names, or
     *                    {@code null} for none
     * @param pageRequest the paging and sorting
     * @return the page
     */
    DalPage<E> read(@Nullable String filter, DalPageRequest pageRequest);

    /**
     * Reads a page of entities without filtering.
     *
     * @param pageRequest the paging and sorting
     * @return the page
     */
    default DalPage<E> read(DalPageRequest pageRequest) {
        return read((String) null, pageRequest);
    }

    /**
     * Reads a page of entities filtered by a filter tree, rendered to the same expression as
     * {@link #read(String, DalPageRequest)} under JSON field names.
     *
     * @param filter      the filter tree, or {@code null} for none
     * @param pageRequest the paging and sorting
     * @return the page
     */
    DalPage<E> read(@Nullable FilterNode filter, DalPageRequest pageRequest);

    /**
     * Reads one entity by id.
     *
     * <p>Empty covers every {@code 404} with a problem body: unknown entity, unknown DAL, or DAL off REST. A
     * {@code 405}, or a bodyless {@code 404}, raises {@link DalClientOperationNotExposedException}.</p>
     *
     * @param id the entity identifier
     * @return the entity, or empty when not found
     */
    Optional<E> readOne(I id);

    /**
     * Updates an entity by id with a merge patch.
     *
     * <p>Empty means the update was applied but the entity is no longer visible to the caller. A missing
     * entity raises {@link DalClientNotFoundException}.</p>
     *
     * @param id    the entity identifier
     * @param patch the properties to apply
     * @return the updated entity, or empty when no longer visible
     */
    Optional<E> update(I id, Object patch);

    /**
     * Deletes an entity by id.
     *
     * @param id the entity identifier
     * @throws DalClientNotFoundException when the entity does not exist
     */
    void delete(I id);
}
