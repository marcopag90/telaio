package com.paganbit.telaio.core.json;

import com.paganbit.telaio.core.exception.DalInvalidSortException;
import org.springframework.data.domain.Sort;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Rewrites a {@link Sort}, replacing every JSON wire name with the Java property name.
 *
 * <p>Direction, case sensitivity, and null handling of each {@link Sort.Order} are preserved. Both the
 * JSON name and the Java name of a property are accepted. A property the entity does not have is
 * rejected with a {@link DalInvalidSortException}.</p>
 *
 * @author Marco Pagan
 * @since 2.0.0
 */
public class JsonFieldNameSortRewriter {

    private final JsonPropertyPathResolver pathResolver;

    /**
     * Creates the rewriter.
     *
     * @param pathResolver the resolver that translates each property path
     */
    public JsonFieldNameSortRewriter(JsonPropertyPathResolver pathResolver) {
        this.pathResolver = pathResolver;
    }

    /**
     * Returns a copy of {@code sort} with every order's property translated from its JSON wire name to
     * the corresponding Java property name on {@code entityType}.
     *
     * @param sort       the caller-supplied sort
     * @param entityType the root entity type the property names are resolved against
     * @return an equivalent sort with property names rewritten to Java property names
     * @throws DalInvalidSortException if an order references a property the entity does not have
     */
    public Sort rewrite(Sort sort, Class<?> entityType) {
        List<Sort.Order> orders = new ArrayList<>();
        for (Sort.Order order : sort) {
            final var resolveJavaPath = pathResolver.resolveJavaPath(entityType, order.getProperty());
            if (!resolveJavaPath.resolved()) {
                throw DalInvalidSortException.unknownProperty(
                    Objects.requireNonNull(resolveJavaPath.unresolvedSegment()), order.getProperty());
            }
            String javaPath = resolveJavaPath.javaPath();
            orders.add(javaPath.equals(order.getProperty()) ? order : order.withProperty(javaPath));
        }
        return Sort.by(orders);
    }
}
