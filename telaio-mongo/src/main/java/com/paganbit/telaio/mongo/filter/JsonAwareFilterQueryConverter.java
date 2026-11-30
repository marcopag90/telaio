package com.paganbit.telaio.mongo.filter;

import com.paganbit.telaio.core.exception.DalInvalidFilterException;
import com.paganbit.telaio.core.json.JsonFieldNameFilterRewriter;
import com.paganbit.telaio.core.json.JsonPropertyPathResolver;
import com.turkraft.springfilter.converter.FilterQueryConverter;
import com.turkraft.springfilter.converter.FilterStringConverter;
import com.turkraft.springfilter.parser.node.FilterNode;
import org.bson.Document;
import org.springframework.data.mapping.context.MappingContext;
import org.springframework.data.mongodb.core.mapping.MongoPersistentEntity;
import org.springframework.data.mongodb.core.mapping.MongoPersistentProperty;
import org.springframework.data.mongodb.core.query.Query;

import java.util.Objects;
import java.util.function.Supplier;

/**
 * {@link FilterQueryConverter} decorator that accepts the JSON names of the properties in a filter.
 *
 * <p>The names are translated to Java names before the conversion; Java names pass through unchanged,
 * and string filters are parsed first. An unknown field, a field the document does not store, or a
 * function without processor raise {@link DalInvalidFilterException}. A literal that does not convert to
 * the type of its field is reported by the conversion. The queries are {@code $expr}-based.</p>
 *
 * @author Marco Pagan
 * @since 2.0.0
 */
public class JsonAwareFilterQueryConverter implements FilterQueryConverter {

    private final FilterQueryConverter delegate;
    private final FilterStringConverter filterStringConverter;
    private final JsonFieldNameFilterRewriter rewriter;
    private final MongoFilterFieldValidator fieldValidator;

    /**
     * Creates the decorator.
     *
     * @param delegate              the converter performing the conversion
     * @param filterStringConverter the parser of the string filters
     * @param pathResolver          the resolver of the JSON names of the properties
     * @param mappingContext        the mapping context telling which properties are stored
     */
    public JsonAwareFilterQueryConverter(
        FilterQueryConverter delegate,
        FilterStringConverter filterStringConverter,
        JsonPropertyPathResolver pathResolver,
        MappingContext<? extends MongoPersistentEntity<?>, MongoPersistentProperty> mappingContext
    ) {
        this.delegate = Objects.requireNonNull(delegate, "FilterQueryConverter delegate must not be null");
        this.filterStringConverter =
            Objects.requireNonNull(filterStringConverter, "FilterStringConverter must not be null");
        this.rewriter = new JsonFieldNameFilterRewriter(
            Objects.requireNonNull(pathResolver, "JsonPropertyPathResolver must not be null"));
        this.fieldValidator = new MongoFilterFieldValidator(
            Objects.requireNonNull(mappingContext, "MappingContext must not be null"));
    }

    @Override
    public Query convert(String filter, Class<?> entityClass) {
        return convert(filterStringConverter.convert(filter), entityClass);
    }

    @Override
    public Query convert(FilterNode filter, Class<?> entityClass) {
        FilterNode rewritten = rewrite(filter, entityClass);
        return guarded(() -> delegate.convert(rewritten, entityClass));
    }

    @Override
    public Document convertToDocument(String filter, Class<?> entityClass) {
        return convertToDocument(filterStringConverter.convert(filter), entityClass);
    }

    @Override
    public Document convertToDocument(FilterNode filter, Class<?> entityClass) {
        FilterNode rewritten = rewrite(filter, entityClass);
        return guarded(() -> delegate.convertToDocument(rewritten, entityClass));
    }

    /**
     * Translates the field names to Java names, then validates them against the mapping.
     */
    private FilterNode rewrite(FilterNode filter, Class<?> entityClass) {
        FilterNode rewritten = rewriter.rewrite(filter, entityClass);
        fieldValidator.validate(rewritten, entityClass);
        return rewritten;
    }

    /**
     * Runs a conversion, reporting a function without processor as a {@link DalInvalidFilterException}.
     */
    private static <R> R guarded(Supplier<R> conversion) {
        try {
            return conversion.get();
        } catch (UnsupportedOperationException e) {
            throw new DalInvalidFilterException("Invalid filter expression", e);
        }
    }
}
