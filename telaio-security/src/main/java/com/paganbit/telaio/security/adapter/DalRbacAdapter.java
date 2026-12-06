package com.paganbit.telaio.security.adapter;

import com.paganbit.telaio.core.adapter.DalOperationType;
import org.springframework.security.core.Authentication;

import java.util.Map;

/**
 * Field-level access control on the payloads and results of DAL operations.
 *
 * <p>The default methods filter nothing. An implementation that hides properties on read must also
 * override {@link #canFilterOn}, or the hidden properties can still be filtered and sorted on.</p>
 *
 * @param <T> the entity type
 * @author Marco Pagan
 * @since 1.0.0
 */
public interface DalRbacAdapter<T> {

    /**
     * Filters the payload of a write operation to the properties the principal may write.
     *
     * <p>Called for {@link DalOperationType#CREATE} and {@link DalOperationType#UPDATE}.</p>
     *
     * @param operation      the operation being performed
     * @param input          the payload, keyed by JSON field name, before binding
     * @param authentication the current authentication
     * @return the payload to persist
     */
    default Map<String, Object> filterInput(
        DalOperationType operation,
        Map<String, Object> input,
        Authentication authentication
    ) {
        return input;
    }

    /**
     * Filters the result of an operation to the properties the principal may read.
     *
     * <p>Called for {@link DalOperationType#CREATE}, {@link DalOperationType#READ} (once per entity of
     * the page), {@link DalOperationType#READ_ONE}, and {@link DalOperationType#UPDATE}. The result is
     * serialized as is: it may be the entity itself or a projection of it, such as a Jackson tree.</p>
     *
     * @param operation      the operation being performed
     * @param entity         the entity produced by the operation, or {@code null}
     * @param authentication the current authentication
     * @return the entity or its projection, or {@code null} when {@code entity} is {@code null}
     */
    default Object filterOutput(
        DalOperationType operation,
        T entity,
        Authentication authentication
    ) {
        return entity;
    }

    /**
     * Returns whether the principal may filter or sort a {@link DalOperationType#READ} on a property.
     *
     * <p>An implementation accepts the properties the principal can read and rejects the others. The path
     * may name each property by its JSON name or by its Java name. The default accepts every property.</p>
     *
     * @param fieldPath      the dot-notation property path, as written by the caller
     * @param authentication the current authentication
     * @return {@code true} to accept the property, {@code false} to reject the read
     * @since 2.0.0
     */
    default boolean canFilterOn(String fieldPath, Authentication authentication) {
        return true;
    }
}
