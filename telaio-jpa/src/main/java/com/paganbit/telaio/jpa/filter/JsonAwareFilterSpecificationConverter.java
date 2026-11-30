package com.paganbit.telaio.jpa.filter;

import com.paganbit.telaio.core.exception.DalInvalidFilterException;
import com.paganbit.telaio.core.json.JsonFieldNameFilterRewriter;
import com.paganbit.telaio.core.json.JsonPropertyPathResolver;
import com.turkraft.springfilter.converter.FilterSpecification;
import com.turkraft.springfilter.converter.FilterSpecificationConverter;
import com.turkraft.springfilter.parser.node.FilterNode;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import org.jspecify.annotations.Nullable;
import org.springframework.core.convert.TypeDescriptor;

import java.util.Objects;
import java.util.Set;

/**
 * {@link FilterSpecificationConverter} decorator that accepts the JSON names of the properties in a
 * filter.
 *
 * <p>The names are translated to Java names in {@link FilterSpecification#toPredicate}, where the entity
 * type is known; Java names pass through unchanged. An unknown field, a field the persistence unit does
 * not map, or a function without processor raise {@link DalInvalidFilterException}. A literal that does
 * not convert to the type of its field is reported by the persistence layer.</p>
 *
 * @author Marco Pagan
 * @since 1.0.0
 */
public class JsonAwareFilterSpecificationConverter implements FilterSpecificationConverter {

    private final FilterSpecificationConverter delegate;
    private final JsonFieldNameFilterRewriter rewriter;

    /**
     * Creates the decorator.
     *
     * @param delegate     the converter performing the conversion
     * @param pathResolver the resolver of the JSON names of the properties
     */
    public JsonAwareFilterSpecificationConverter(
        FilterSpecificationConverter delegate,
        JsonPropertyPathResolver pathResolver
    ) {
        this.delegate = Objects.requireNonNull(delegate, "FilterSpecificationConverter delegate must not be null");
        this.rewriter = new JsonFieldNameFilterRewriter(
            Objects.requireNonNull(pathResolver, "JsonPropertyPathResolver must not be null"));
    }

    @Override
    public <T> FilterSpecification<T> convert(String query) {
        return wrap(delegate.<T>convert(query).getFilter());
    }

    @Override
    public <T> FilterSpecification<T> convert(FilterNode node) {
        return wrap(node);
    }

    @Override
    public String convert(FilterSpecification<?> specification) {
        return delegate.convert(specification);
    }

    @Override
    @SuppressWarnings("squid:S2638")
    public @Nullable Set<ConvertiblePair> getConvertibleTypes() {
        return delegate.getConvertibleTypes();
    }

    @Override
    public @Nullable Object convert(@Nullable Object source, TypeDescriptor sourceType, TypeDescriptor targetType) {
        if (source instanceof String query) {
            return convert(query);
        }
        if (source instanceof FilterNode node) {
            return convert(node);
        }
        if (source instanceof FilterSpecification<?> specification) {
            return convert(specification);
        }
        return delegate.convert(source, sourceType, targetType);
    }

    /**
     * Wraps a filter in a {@link FilterSpecification} that translates and validates its field names
     * against the root entity type, then delegates the predicate.
     */
    private <T> FilterSpecification<T> wrap(FilterNode node) {
        return new FilterSpecification<>() {

            @Override
            public FilterNode getFilter() {
                return node;
            }

            @Override
            public @Nullable Predicate toPredicate(
                Root<T> root,
                CriteriaQuery<?> query,
                CriteriaBuilder criteriaBuilder
            ) {
                FilterNode filterNode = rewriter.rewrite(node, root.getJavaType());
                JpaFilterFieldValidator.validate(filterNode, root.getModel());
                try {
                    return delegate.<T>convert(filterNode).toPredicate(root, query, criteriaBuilder);
                } catch (UnsupportedOperationException e) {
                    throw new DalInvalidFilterException("Invalid filter expression", e);
                }
            }
        };
    }
}
