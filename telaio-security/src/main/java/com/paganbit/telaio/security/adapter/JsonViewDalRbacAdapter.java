package com.paganbit.telaio.security.adapter;

import com.fasterxml.jackson.annotation.JsonView;
import com.paganbit.telaio.core.adapter.DalOperationType;
import com.paganbit.telaio.core.json.JsonPropertyPathResolver;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.GenericTypeResolver;
import org.springframework.security.core.Authentication;
import org.springframework.util.CollectionUtils;
import tools.jackson.databind.*;
import tools.jackson.databind.introspect.AnnotatedClass;
import tools.jackson.databind.introspect.BeanPropertyDefinition;
import tools.jackson.databind.introspect.ClassIntrospector;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * {@link DalRbacAdapter} that delegates field-level filtering to Jackson {@link JsonView}.
 *
 * <p>The entity's properties carry {@code @JsonView}, on the field or per accessor, and a subclass
 * implements {@link #resolveView} to pick the view of the current principal and operation. Output is
 * serialized through the view; input keys whose property is not in the view are dropped; a filter or
 * sort may reference only properties in the read view.</p>
 *
 * <p>A property with no {@code @JsonView} is in no view: {@link MapperFeature#DEFAULT_VIEW_INCLUSION}
 * is disabled on the adapter's mapper.</p>
 *
 * @param <T> the entity type
 * @author Marco Pagan
 * @since 1.0.0
 */
public abstract class JsonViewDalRbacAdapter<T> implements DalRbacAdapter<T> {

    /**
     * View no property carries; selects nothing.
     */
    private interface NoAccessView {
    }

    /**
     * Shared empty result for a property carrying no {@code @JsonView}.
     */
    private static final Class<?>[] NO_VIEWS = new Class<?>[0];

    private final Class<T> exposedType = resolveExposedType();

    private final Map<Class<?>, Map<String, PropertyInfo>> deserializationProperties = new ConcurrentHashMap<>();

    /**
     * Serialization-view properties per bean class, keyed by JSON name and by Java name.
     */
    private final Map<Class<?>, Map<String, PropertyInfo>> serializationProperties = new ConcurrentHashMap<>();

    private ObjectMapper viewMapper = secureViewMapper(JsonMapper.builder().build());

    /**
     * Sets the mapper the views are applied with; its configuration is used with default view
     * inclusion disabled.
     *
     * @param objectMapper the application mapper
     */
    @Autowired
    public void setObjectMapper(ObjectMapper objectMapper) {
        this.viewMapper = secureViewMapper(objectMapper);
    }

    private static ObjectMapper secureViewMapper(ObjectMapper base) {
        return base.rebuild()
            .disable(MapperFeature.DEFAULT_VIEW_INCLUSION)
            .build();
    }

    @SuppressWarnings("unchecked")
    private Class<T> resolveExposedType() {
        Class<?>[] args = GenericTypeResolver.resolveTypeArguments(getClass(), JsonViewDalRbacAdapter.class);
        if (args == null || args.length < 1 || args[0] == null) {
            throw new IllegalStateException(
                "Unable to resolve the exposed entity type for " + getClass().getName());
        }
        return (Class<T>) args[0];
    }

    /**
     * Returns the view to apply for the given operation and principal.
     *
     * @param operation      the operation being performed
     * @param authentication the current authentication
     * @return the view class, or {@code null} to expose and accept no property
     */
    protected abstract @Nullable Class<?> resolveView(DalOperationType operation, Authentication authentication);

    // ------------------------------------------------------------------------
    // Input filtering
    // ------------------------------------------------------------------------

    @Override
    @SuppressWarnings("unchecked")
    public Map<String, Object> filterInput(DalOperationType op, Map<String, Object> input, Authentication auth) {
        if (op != DalOperationType.CREATE && op != DalOperationType.UPDATE) {
            return input; // input filtering applies to writes only
        }
        if (CollectionUtils.isEmpty(input)) {
            return input;
        }
        Class<?> view = resolveView(op, auth);
        JsonNode tree = viewMapper.valueToTree(input);
        if (!(tree instanceof ObjectNode root)) {
            return input;
        }
        pruneInput(root, exposedType, view);
        return viewMapper.convertValue(root, Map.class);
    }

    private void pruneInput(ObjectNode node, Class<?> beanClass, Class<?> view) {
        Map<String, PropertyInfo> properties = deserializationProperties(beanClass);
        for (String field : new ArrayList<>(node.propertyNames())) {
            PropertyInfo info = properties.get(field);
            if (info == null || !isInView(info.views(), view)) {
                node.remove(field);
                continue;
            }
            JsonNode child = node.get(field);
            if (child instanceof ObjectNode objectChild) {
                pruneInput(objectChild, rawContentClass(info.type()), view);
            } else if (child instanceof ArrayNode arrayChild) {
                for (JsonNode element : arrayChild) {
                    if (element instanceof ObjectNode objectElement) {
                        pruneInput(objectElement, rawContentClass(info.type()), view);
                    }
                }
            }
        }
    }

    // ------------------------------------------------------------------------
    // Output filtering
    // ------------------------------------------------------------------------

    @Override
    public Object filterOutput(DalOperationType op, T entity, Authentication auth) {
        if (entity == null) {
            return null;
        }
        Class<?> view = resolveView(op, auth);
        Class<?> effectiveView = view != null ? view : NoAccessView.class;
        Class<?> type = entity.getClass();
        try {
            // Serialize through the view to drop out-of-view fields, then parse the result back into a
            // tree. Returning the tree (rather than re-binding it to an entity) preserves read-only
            // properties, such as @JsonProperty(access = READ_ONLY), that Jackson would otherwise ignore
            // on deserialization, even when they are visible in the active view.
            String json = viewMapper.writerWithView(effectiveView).writeValueAsString(entity);
            return viewMapper.readTree(json);
        } catch (RuntimeException e) {
            throw new IllegalStateException("Failed to filter output for type " + type.getName(), e);
        }
    }

    // ------------------------------------------------------------------------
    // Filter-field check
    // ------------------------------------------------------------------------

    /**
     * {@inheritDoc}
     *
     * <p>Every segment is resolved against the serialization view of its bean, under its JSON or Java
     * name, and must carry the read view; a property with no {@code @JsonView} is denied. The keys of a
     * map pass unchecked, but the segments after a key are checked against the value bean. Checking
     * stops at an {@code Object} or {@code JsonNode} property, at a map of such values, or at a reference
     * accessor. A segment on a scalar or an unknown segment is denied, and so is every property when
     * {@link #resolveView} returns {@code null}.</p>
     */
    @Override
    public boolean canFilterOn(String fieldPath, Authentication auth) {
        Class<?> view = resolveView(DalOperationType.READ, auth);
        return view != null
            && isPathInView(List.of(fieldPath.split("\\.")), viewMapper.constructType(exposedType), view);
    }

    /**
     * Returns whether every declared property along {@code segments} carries {@code view}, with the
     * walking rules of {@code JsonPropertyPathResolver.resolveJavaPath} plus a descent into the value
     * bean of a map.
     */
    private boolean isPathInView(List<String> segments, JavaType type, Class<?> view) {
        if (segments.isEmpty()) {
            return true;
        }
        String segment = segments.getFirst();
        JavaType element = JsonPropertyPathResolver.unwrapElements(type);
        if (JsonPropertyPathResolver.isReferenceKeySegment(segment)) {
            return true;
        }
        if (element.isMapLikeType()) {
            // This segment is a map key, not a declared property; the rest applies to the map's values.
            return isMapContentInView(rest(segments), element, view);
        }
        if (JsonPropertyPathResolver.isOpaque(element)) {
            return true;
        }
        if (JsonPropertyPathResolver.isLeaf(element)) {
            return false;
        }
        PropertyInfo info = serializationProperties(element.getRawClass()).get(segment);
        return info != null
            && isInView(info.views(), view)
            && isPathInView(rest(segments), info.type(), view);
    }

    private boolean isMapContentInView(List<String> segments, JavaType map, Class<?> view) {
        JavaType value = JsonPropertyPathResolver.unwrapElements(map.getContentType());
        if (JsonPropertyPathResolver.isOpaque(value) || JsonPropertyPathResolver.isLeaf(value)) {
            return true; // nothing introspectable below the keys
        }
        return isPathInView(segments, value, view);
    }

    private static List<String> rest(List<String> segments) {
        return segments.subList(1, segments.size());
    }

    // ------------------------------------------------------------------------
    // View introspection
    // ------------------------------------------------------------------------

    private boolean isInView(Class<?>[] propertyViews, Class<?> activeView) {
        if (activeView == null) {
            return false;
        }
        for (Class<?> propertyView : propertyViews) {
            if (propertyView.isAssignableFrom(activeView)) {
                return true;
            }
        }
        return false;
    }

    private Map<String, PropertyInfo> deserializationProperties(Class<?> beanClass) {
        return deserializationProperties.computeIfAbsent(beanClass, this::introspectDeserialization);
    }

    private Map<String, PropertyInfo> serializationProperties(Class<?> beanClass) {
        return serializationProperties.computeIfAbsent(beanClass, this::introspectSerialization);
    }

    private Map<String, PropertyInfo> introspectDeserialization(Class<?> beanClass) {
        DeserializationConfig config = viewMapper.deserializationConfig();
        ClassIntrospector introspector = config.classIntrospectorInstance().forOperation(config);
        JavaType type = viewMapper.constructType(beanClass);
        AnnotatedClass annotatedClass = introspector.introspectClassAnnotations(type);
        BeanDescription description = introspector.introspectForDeserialization(type, annotatedClass);
        Map<String, PropertyInfo> properties = new HashMap<>();
        for (BeanPropertyDefinition property : description.findProperties()) {
            properties.put(property.getName(), new PropertyInfo(property.getPrimaryType(), viewsOf(property)));
        }
        return properties;
    }

    private Map<String, PropertyInfo> introspectSerialization(Class<?> beanClass) {
        SerializationConfig config = viewMapper.serializationConfig();
        ClassIntrospector introspector = config.classIntrospectorInstance().forOperation(config);
        JavaType type = viewMapper.constructType(beanClass);
        AnnotatedClass annotatedClass = introspector.introspectClassAnnotations(type);
        BeanDescription description = introspector.introspectForSerialization(type, annotatedClass);
        // Only properties Jackson would actually write: a WRITE_ONLY property is listed by the introspector
        // but never serialized, so it must not be filterable either.
        List<BeanPropertyDefinition> serialized = description.findProperties().stream()
            .filter(BeanPropertyDefinition::couldSerialize)
            .toList();
        Map<String, PropertyInfo> properties = new HashMap<>();
        // Wire names first so that a JSON name always wins over a Java name spelled the same way.
        for (BeanPropertyDefinition property : serialized) {
            properties.put(property.getName(), new PropertyInfo(property.getPrimaryType(), viewsOf(property)));
        }
        for (BeanPropertyDefinition property : serialized) {
            properties.putIfAbsent(
                property.getInternalName(), new PropertyInfo(property.getPrimaryType(), viewsOf(property)));
        }
        return properties;
    }

    /**
     * Returns the views a property carries, as Jackson resolves them for the view the property was
     * introspected for.
     */
    private static Class<?>[] viewsOf(BeanPropertyDefinition property) {
        Class<?>[] views = property.findViews();
        return views != null ? views : NO_VIEWS;
    }

    private Class<?> rawContentClass(JavaType type) {
        JavaType current = type;
        while (current.isContainerType()) {
            current = current.getContentType();
        }
        return current.getRawClass();
    }

    record PropertyInfo(JavaType type, Class<?>[] views) {

        @Override
        public boolean equals(@Nullable Object o) {
            if (this == o) {
                return true;
            }
            return o instanceof PropertyInfo(JavaType otherType, Class<?>[] otherViews)
                && Objects.equals(type, otherType)
                && Arrays.equals(views, otherViews);
        }

        @Override
        public int hashCode() {
            return 31 * Objects.hashCode(type) + Arrays.hashCode(views);
        }

        @Override
        public @NonNull String toString() {
            return "PropertyInfo[type=" + type + ", views=" + Arrays.toString(views) + "]";
        }
    }
}
