package com.paganbit.telaio.mongo.filter;

import com.paganbit.telaio.core.exception.DalInvalidFilterException;
import com.paganbit.telaio.core.filter.FilterNodes;
import com.turkraft.springfilter.parser.node.FieldNode;
import com.turkraft.springfilter.parser.node.FilterNode;
import org.springframework.data.core.TypeInformation;
import org.springframework.data.mapping.context.MappingContext;
import org.springframework.data.mongodb.core.mapping.MongoPersistentEntity;
import org.springframework.data.mongodb.core.mapping.MongoPersistentProperty;

import java.util.List;
import java.util.Set;

/**
 * Checks that every field path of a filter addresses a persistent property of the mapping context.
 *
 * <p>Paths are walked through embedded documents; collections are unwrapped to their element type. Below
 * a {@code Map} or {@code Object} property the segments are dynamic keys, accepted unless they start with
 * {@code $}. A reference may be followed by {@code $id}, {@code $ref}, or {@code $db} only. Nothing may
 * follow a simple property.</p>
 *
 * @author Marco Pagan
 * @since 2.0.0
 */
final class MongoFilterFieldValidator {

    private static final Set<String> REFERENCE_KEYS = Set.of("$id", "$ref", "$db");

    private final MappingContext<? extends MongoPersistentEntity<?>, MongoPersistentProperty> mappingContext;

    MongoFilterFieldValidator(
        MappingContext<? extends MongoPersistentEntity<?>, MongoPersistentProperty> mappingContext
    ) {
        this.mappingContext = mappingContext;
    }

    /**
     * Validates every field path of a filter.
     *
     * @param filter      the filter, with its field names in Java property names
     * @param entityClass the document class the filter is rooted at
     * @throws DalInvalidFilterException when a path segment does not address a persistent property
     */
    void validate(FilterNode filter, Class<?> entityClass) {
        MongoPersistentEntity<?> root = mappingContext.getRequiredPersistentEntity(entityClass);
        for (FieldNode field : FilterNodes.fieldNodes(filter)) {
            validatePath(field.getName(), root);
        }
    }

    private void validatePath(String path, MongoPersistentEntity<?> root) {
        List<String> segments = List.of(path.split("\\."));
        MongoPersistentEntity<?> current = root;
        for (int i = 0; i < segments.size(); i++) {
            String segment = segments.get(i);
            if (current == null) {
                // A previous segment resolved to a simple property: nothing can follow it.
                throw DalInvalidFilterException.unknownField(segment, path);
            }
            MongoPersistentProperty property = current.getPersistentProperty(segment);
            if (property == null) {
                throw DalInvalidFilterException.unknownField(segment, path);
            }
            List<String> tail = segments.subList(i + 1, segments.size());
            if (property.isDbReference() || property.isDocumentReference()) {
                validateReferenceKeys(tail, path);
                return;
            }
            if (isSchemaless(property)) {
                validateDynamicKeys(tail, path);
                return;
            }
            current = property.isEntity() ? mappingContext.getPersistentEntity(property) : null;
        }
    }

    /**
     * A reference may stand alone or be followed by exactly one of the {@link #REFERENCE_KEYS}.
     */
    private static void validateReferenceKeys(List<String> tail, String path) {
        boolean allowed = tail.isEmpty() || (tail.size() == 1 && REFERENCE_KEYS.contains(tail.getFirst()));
        if (!allowed) {
            throw DalInvalidFilterException.unknownField(tail.getFirst(), path);
        }
    }

    /**
     * The segments below a schemaless property are dynamic keys, accepted unless they start with {@code $}.
     */
    private static void validateDynamicKeys(List<String> keys, String path) {
        for (String key : keys) {
            if (key.startsWith("$")) {
                throw DalInvalidFilterException.unknownField(key, path);
            }
        }
    }

    /**
     * Whether a property, or the element of a collection property, is a {@code Map} or an {@code Object}.
     */
    private static boolean isSchemaless(MongoPersistentProperty property) {
        TypeInformation<?> element = property.getTypeInformation().getRequiredActualType();
        return property.isMap() || element.isMap() || Object.class.equals(element.getType());
    }
}
