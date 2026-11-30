package com.paganbit.telaio.mongo.sort;

import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.mapping.MongoPersistentEntity;
import org.springframework.data.mongodb.core.mapping.MongoPersistentProperty;

/**
 * Resolves the default {@link Sort} of a Mongo entity: ascending by its id property, or by the {@code _id}
 * field without one.
 *
 * @author Marco Pagan
 * @since 2.0.0
 */
public final class EntityDefaultSortResolver {

    private static final String RAW_ID_FIELD = "_id";

    private EntityDefaultSortResolver() {
    }

    /**
     * Returns the default sort of an entity.
     *
     * @param entity the mapping metadata of the entity
     * @return the sort
     */
    public static Sort resolve(MongoPersistentEntity<?> entity) {
        MongoPersistentProperty idProperty = entity.getIdProperty();
        if (idProperty != null) {
            return Sort.by(Sort.Direction.ASC, idProperty.getName());
        }
        return Sort.by(Sort.Direction.ASC, RAW_ID_FIELD);
    }
}
