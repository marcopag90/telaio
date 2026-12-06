package com.paganbit.telaio.openapi.introspection;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.paganbit.telaio.core.json.JsonPropertyPathResolver;
import io.swagger.v3.core.converter.AnnotatedType;
import io.swagger.v3.core.converter.ModelConverters;
import io.swagger.v3.core.converter.ResolvedSchema;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.media.ObjectSchema;
import io.swagger.v3.oas.models.media.Schema;
import org.jspecify.annotations.Nullable;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Objects;
import java.util.Set;

/**
 * Resolves the OpenAPI {@link Schema} of a type and registers it, with the schemas it references, in the
 * {@code components/schemas} of a document.
 *
 * <p>The Jackson annotations and the Bean Validation constraints of the type are honored. The
 * {@link JsonProperty.Access} of each property is applied as {@code readOnly} or {@code writeOnly}.</p>
 *
 * @author Marco Pagan
 * @since 1.0.0
 */
public class DalEntitySchemaResolver {

    private static final String REF_PREFIX = "#/components/schemas/";

    private final @Nullable JsonPropertyPathResolver jsonPathResolver;

    /**
     * Creates a resolver that does not reapply the property access.
     */
    public DalEntitySchemaResolver() {
        this(null);
    }

    /**
     * Creates the resolver.
     *
     * @param jsonPathResolver the resolver of the JSON names of the properties, or {@code null} to skip
     *                         the property access
     */
    public DalEntitySchemaResolver(@Nullable JsonPropertyPathResolver jsonPathResolver) {
        this.jsonPathResolver = jsonPathResolver;
    }

    /**
     * Resolves the schema of a type, registers it and the schemas it references without overwriting the
     * existing ones, and returns a reference to it.
     *
     * @param type    the type to resolve
     * @param openApi the document receiving the schemas
     * @return a {@code $ref} schema, or an inline object schema when the type resolves to no named model
     */
    public Schema<Object> resolveAndRegister(Class<?> type, OpenAPI openApi) {
        Components components = ensureComponents(openApi);
        ResolvedSchema resolved = ModelConverters.getInstance()
            .resolveAsResolvedSchema(new AnnotatedType(type).resolveAsRef(true));
        if (resolved == null || resolved.schema == null) {
            return new ObjectSchema();
        }
        if (resolved.referencedSchemas != null) {
            resolved.referencedSchemas.forEach((name, schema) ->
                components.getSchemas().putIfAbsent(name, schema));
        }
        applyJacksonAccess(type, components, resolved.schema.get$ref());
        return asObjectSchema(resolved.schema);
    }

    /**
     * Reapplies the {@link JsonProperty.Access} of each field to the registered schema.
     */
    private void applyJacksonAccess(Class<?> type, Components components, @Nullable String entityRef) {
        if (jsonPathResolver == null || entityRef == null || !entityRef.startsWith(REF_PREFIX)) {
            return;
        }
        Schema<?> entitySchema = components.getSchemas().get(entityRef.substring(REF_PREFIX.length()));
        if (entitySchema == null || entitySchema.getProperties() == null) {
            return;
        }
        for (Field field : declaredFields(type)) {
            JsonProperty annotation = field.getAnnotation(JsonProperty.class);
            if (annotation == null) {
                continue;
            }
            if (annotation.access() == JsonProperty.Access.READ_ONLY) {
                markAccess(type, entitySchema, field.getName(), true);
            } else if (annotation.access() == JsonProperty.Access.WRITE_ONLY) {
                markAccess(type, entitySchema, field.getName(), false);
            }
        }
    }

    /**
     * Marks the property of a field as {@code readOnly} or {@code writeOnly}, under the JSON name of the
     * matching view, falling back to the name of the other view.
     */
    private void markAccess(Class<?> type, Schema<?> entitySchema, String fieldName, boolean readOnly) {
        String jsonName = Objects.requireNonNull(jsonPathResolver).toJsonPath(type, fieldName, readOnly);
        if (jsonName == null) {
            jsonName = jsonPathResolver.toJsonPath(type, fieldName, !readOnly);
        }
        if (jsonName == null) {
            return;
        }
        Schema<?> property = entitySchema.getProperties().get(jsonName);
        if (property == null) {
            return;
        }
        if (readOnly) {
            property.setReadOnly(true);
        } else {
            property.setWriteOnly(true);
        }
    }

    private static Set<Field> declaredFields(Class<?> type) {
        Set<Field> fields = new HashSet<>();
        for (Class<?> current = type; current != null && current != Object.class;
             current = current.getSuperclass()) {
            for (Field field : current.getDeclaredFields()) {
                if (!Modifier.isStatic(field.getModifiers()) && !field.isSynthetic()) {
                    fields.add(field);
                }
            }
        }
        return fields;
    }

    /**
     * Narrows the raw schema of swagger-core, which is only read downstream.
     */
    @SuppressWarnings("unchecked")
    private static Schema<Object> asObjectSchema(Schema<?> schema) {
        return (Schema<Object>) schema;
    }

    /**
     * Returns the components of a document, creating them and their schema map when missing.
     *
     * @param openApi the document
     * @return the components, with a non-null schema map
     */
    public Components ensureComponents(OpenAPI openApi) {
        if (openApi.getComponents() == null) {
            openApi.setComponents(new Components());
        }
        Components components = openApi.getComponents();
        if (components.getSchemas() == null) {
            components.setSchemas(new LinkedHashMap<>());
        }
        return components;
    }
}
