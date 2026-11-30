package com.paganbit.telaio.jpa.sort;

import jakarta.persistence.metamodel.*;
import org.springframework.data.domain.Sort;

import java.util.Comparator;
import java.util.List;

/**
 * Resolves the default {@link Sort} of a JPA entity from its primary key.
 *
 * <p>The sort is ascending by the id attribute, or by each attribute of a composite id in name order. The
 * attributes of an {@code @EmbeddedId} are prefixed with the id attribute name.</p>
 *
 * @author Marco Pagan
 * @since 1.0.0
 */
public final class EntityDefaultSortResolver {

    private EntityDefaultSortResolver() {
    }

    /**
     * Returns the default sort of an entity.
     *
     * @param <E>        the entity type
     * @param entityType the metamodel type of the entity
     * @return the sort
     */
    @SuppressWarnings("unchecked")
    public static <E> Sort resolve(EntityType<E> entityType) {
        if (entityType.hasSingleIdAttribute()) {
            Class<Object> idJavaType = (Class<Object>) entityType.getIdType().getJavaType();
            SingularAttribute<? super E, ?> idAttr = entityType.getId(idJavaType);
            if (idAttr.getType().getPersistenceType() == Type.PersistenceType.EMBEDDABLE) {
                EmbeddableType<?> embeddable = (EmbeddableType<?>) idAttr.getType();
                List<Sort.Order> orders = embeddable.getSingularAttributes().stream()
                    .sorted(Comparator.comparing(Attribute::getName))
                    .map(attr -> Sort.Order.asc(idAttr.getName() + "." + attr.getName()))
                    .toList();
                return Sort.by(orders);
            }
            return Sort.by(Sort.Direction.ASC, idAttr.getName());
        }
        List<Sort.Order> orders = entityType.getIdClassAttributes().stream()
            .sorted(Comparator.comparing(Attribute::getName))
            .map(attr -> Sort.Order.asc(attr.getName()))
            .toList();
        return Sort.by(orders);
    }
}
