package com.paganbit.telaio.openapi.generator;

import com.paganbit.telaio.core.json.JsonPropertyPathResolver;
import com.paganbit.telaio.web.DalRestApiV1;
import io.swagger.v3.oas.models.media.StringSchema;
import io.swagger.v3.oas.models.parameters.Parameter;
import org.jspecify.annotations.Nullable;
import org.springdoc.core.utils.Constants;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

/**
 * Builds the {@code q} query {@link Parameter} of a DAL entity.
 *
 * <p>The description points to the Spring Filter language. With examples enabled, one example filter
 * derived from the fields of the entity, under their JSON names, is attached.</p>
 *
 * @author Marco Pagan
 * @since 1.0.0
 */
public class FilterParameterDescriber {

    private static final String FILTER_DESCRIPTION =
        "Optional filter expression in the "
            + "[Turkraft Spring Filter](https://github.com/turkraft/springfilter) query language.";

    private final JsonPropertyPathResolver jsonPathResolver;
    private final Predicate<Class<?>> simpleTypePredicate;
    private final boolean includeExamples;

    /**
     * Creates the describer.
     *
     * @param jsonPathResolver    the resolver of the JSON names of the fields
     * @param simpleTypePredicate the predicate telling which field types are filterable
     * @param includeExamples     whether an example filter is attached
     */
    public FilterParameterDescriber(
        JsonPropertyPathResolver jsonPathResolver,
        Predicate<Class<?>> simpleTypePredicate,
        boolean includeExamples
    ) {
        this.jsonPathResolver = jsonPathResolver;
        this.simpleTypePredicate = simpleTypePredicate;
        this.includeExamples = includeExamples;
    }

    /**
     * Builds the {@code q} parameter of an entity type.
     *
     * @param entityClass the entity type
     * @return the parameter
     */
    public Parameter describe(Class<?> entityClass) {
        Parameter parameter = new Parameter()
            .name(DalRestApiV1.REQUEST_PARAM_FILTER)
            .in(Constants.QUERY_PARAM)
            .required(false)
            .description(FILTER_DESCRIPTION)
            .schema(new StringSchema());

        if (includeExamples) {
            String example = exampleFilter(filterableFields(entityClass));
            if (example != null) {
                parameter.example(example);
            }
        }
        return parameter;
    }

    /**
     * Returns the serialized, simple-typed instance fields of an entity, inherited ones included.
     */
    private List<FieldInfo> filterableFields(Class<?> entityClass) {
        List<FieldInfo> result = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (Class<?> current = entityClass; current != null && current != Object.class;
             current = current.getSuperclass()) {
            for (Field field : current.getDeclaredFields()) {
                FieldInfo info = toFilterableField(entityClass, field, seen);
                if (info != null) {
                    result.add(info);
                }
            }
        }
        return result;
    }

    /**
     * Maps a field to a {@link FieldInfo}, or to {@code null} when it is static, synthetic, shadowed by a
     * subclass field, not simple-typed, or not serialized.
     */
    private @Nullable FieldInfo toFilterableField(Class<?> entityClass, Field field, Set<String> seen) {
        if (Modifier.isStatic(field.getModifiers()) || field.isSynthetic()) {
            return null;
        }
        if (!seen.add(field.getName())) {
            return null;
        }
        if (!simpleTypePredicate.test(field.getType())) {
            return null;
        }
        String jsonName = jsonPathResolver.toJsonPath(entityClass, field.getName(), true);
        return jsonName == null ? null : new FieldInfo(jsonName, field.getType());
    }

    /**
     * Returns one example filter: a like on the first {@code String} field, else a greater-than on the
     * first numeric field, else an equality on the first field.
     */
    private @Nullable String exampleFilter(List<FieldInfo> fields) {
        for (FieldInfo field : fields) {
            if (field.type() == String.class) {
                return field.jsonName() + " ~ '*text*'";
            }
        }
        for (FieldInfo field : fields) {
            if (Number.class.isAssignableFrom(boxed(field.type()))) {
                return field.jsonName() + " > 0";
            }
        }
        return fields.isEmpty() ? null : fields.getFirst().jsonName() + " : 'value'";
    }

    private static Class<?> boxed(Class<?> type) {
        if (type == int.class) return Integer.class;
        if (type == long.class) return Long.class;
        if (type == double.class) return Double.class;
        if (type == float.class) return Float.class;
        if (type == short.class) return Short.class;
        if (type == byte.class) return Byte.class;
        return type;
    }

    /**
     * A filterable field: its JSON name and its declared type.
     */
    private record FieldInfo(String jsonName, Class<?> type) {
    }
}
