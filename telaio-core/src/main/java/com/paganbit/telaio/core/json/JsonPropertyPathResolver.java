package com.paganbit.telaio.core.json;

import com.paganbit.telaio.introspection.DefaultSimpleTypePredicate;
import org.jspecify.annotations.Nullable;
import tools.jackson.databind.BeanDescription;
import tools.jackson.databind.JavaType;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.cfg.MapperConfig;
import tools.jackson.databind.introspect.AnnotatedClass;
import tools.jackson.databind.introspect.BeanPropertyDefinition;
import tools.jackson.databind.introspect.ClassIntrospector;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Translates dot-notation property paths between <em>Java</em> names and <em>JSON</em> wire names
 * for a given root type. {@code @JsonProperty} and {@code PropertyNamingStrategy} renames are
 * honored, across nested objects and collections.
 *
 * <p>The forward direction ({@link #toJsonPath}, {@link #toJsonPaths}) maps Java names to wire names;
 * an unresolvable segment yields {@code null}. The reverse direction maps wire names back to Java
 * names: {@link #resolveJavaPath} reports the first segment that does not resolve, {@link #toJavaPath}
 * is its lenient form.</p>
 *
 * @author Marco Pagan
 * @since 1.0.0
 */
public class JsonPropertyPathResolver {

    /**
     * Reference accessor segments a backend may append to a property path; never checked against the
     * bean.
     */
    private static final Set<String> REFERENCE_KEY_SEGMENTS = Set.of("$id", "$ref", "$db");

    private static final DefaultSimpleTypePredicate SIMPLE_TYPES = new DefaultSimpleTypePredicate();

    private final ObjectMapper objectMapper;

    private final Map<Class<?>, Map<String, PropertyMeta>> serializationNames = new ConcurrentHashMap<>();
    private final Map<Class<?>, Map<String, PropertyMeta>> deserializationNames = new ConcurrentHashMap<>();
    private final Map<Class<?>, Map<String, PropertyMeta>> javaNames = new ConcurrentHashMap<>();

    /**
     * Creates the resolver.
     *
     * @param objectMapper the mapper whose naming configuration the translation follows
     */
    public JsonPropertyPathResolver(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    /**
     * The outcome of a reverse ({@code JSON → Java}) path resolution.
     *
     * @param javaPath          the path translated to Java property names; segments that could not be
     *                          resolved are kept verbatim
     * @param unresolvedSegment the first segment that failed to resolve on a bean type, or {@code null}
     *                          when every checked segment resolved
     * @since 2.0.0
     */
    public record JavaPathResolution(String javaPath, @Nullable String unresolvedSegment) {

        /**
         * Returns whether the whole path resolved.
         *
         * @return {@code true} when {@link #unresolvedSegment()} is {@code null}
         */
        public boolean resolved() {
            return unresolvedSegment == null;
        }
    }

    /**
     * Translates a single dot-notation Java-property path into its JSON-name equivalent.
     *
     * @param rootType         the type the path is rooted at
     * @param javaPath         the dot-notation path of Java property names
     * @param forSerialization {@code true} for the serialization view, in which a property Jackson never
     *                         writes does not resolve; {@code false} for the deserialization view
     * @return the translated JSON-name path, or {@code null} if any segment cannot be resolved
     */
    public @Nullable String toJsonPath(Class<?> rootType, String javaPath, boolean forSerialization) {
        JavaType currentType = objectMapper.constructType(rootType);
        StringBuilder jsonPath = new StringBuilder();
        for (String part : javaPath.split("\\.")) {
            Class<?> beanClass = rawContentClass(currentType);
            PropertyMeta meta = jsonNames(beanClass, forSerialization).get(part);
            if (meta == null) {
                return null;
            }
            appendSegment(jsonPath, meta.name());
            currentType = meta.type();
        }
        return jsonPath.toString();
    }

    /**
     * Translates a single dot-notation JSON-name path into its Java-property path, leniently: a segment
     * that cannot be matched, and every segment after it, is kept verbatim.
     *
     * <p>Serialization names, deserialization names, and Java names are all accepted.</p>
     *
     * @param rootType the type the path is rooted at
     * @param jsonPath the dot-notation path of JSON wire names
     * @return the path translated to Java property names, with unresolvable segments left unchanged
     */
    public String toJavaPath(Class<?> rootType, String jsonPath) {
        return resolveJavaPath(rootType, jsonPath).javaPath();
    }

    /**
     * Resolves a dot-notation JSON-name path against {@code rootType}, translating every segment to its
     * Java property name and reporting the first segment that does not exist on the bean type it is
     * applied to.
     *
     * <p>Segments are checked as long as the current type is a bean, with collections and arrays
     * unwrapped to their element type; a segment applied to a scalar type is reported as unresolved.
     * Checking stops, and the remaining segments pass through verbatim, once the path enters an
     * {@linkplain #isOpaque opaque} type or reaches a {@linkplain #isReferenceKeySegment reference
     * accessor} segment.</p>
     *
     * @param rootType the type the path is rooted at
     * @param jsonPath the dot-notation path of JSON or Java property names
     * @return the resolution outcome, never {@code null}
     * @since 2.0.0
     */
    public JavaPathResolution resolveJavaPath(Class<?> rootType, String jsonPath) {
        JavaType currentType = objectMapper.constructType(rootType);
        StringBuilder javaPath = new StringBuilder();
        String unresolvedSegment = null;
        boolean checking = true;
        for (String part : jsonPath.split("\\.")) {
            if (checking) {
                JavaType element = unwrapElements(currentType);
                if (isReferenceKeySegment(part) || isOpaque(element)) {
                    // Dynamic keys or a reference accessor: this and every remaining segment pass through.
                    checking = false;
                } else if (isLeaf(element)) {
                    // A segment applied to a scalar can never resolve.
                    unresolvedSegment = part;
                    checking = false;
                } else {
                    PropertyMeta meta = javaNames(element.getRawClass()).get(part);
                    if (meta != null) {
                        appendSegment(javaPath, meta.name());
                        currentType = meta.type();
                        continue;
                    }
                    // Unknown on a bean type: report it, and stop tracking the type chain; this and every
                    // remaining segment pass through unchanged.
                    unresolvedSegment = part;
                    checking = false;
                }
            }
            appendSegment(javaPath, part);
        }
        return new JavaPathResolution(javaPath.toString(), unresolvedSegment);
    }

    /**
     * Translates a set of Java-property paths into their JSON-name equivalents, dropping any path that
     * cannot be resolved.
     *
     * @param rootType         the type the paths are rooted at
     * @param javaPaths        the dot-notation paths of Java property names
     * @param forSerialization {@code true} for the serialization view, {@code false} for the
     *                         deserialization view
     * @return the resolvable paths translated to JSON names
     */
    public Set<String> toJsonPaths(Class<?> rootType, Set<String> javaPaths, boolean forSerialization) {
        Set<String> result = new HashSet<>();
        for (String javaPath : javaPaths) {
            String jsonPath = toJsonPath(rootType, javaPath, forSerialization);
            if (jsonPath != null) {
                result.add(jsonPath);
            }
        }
        return result;
    }

    /**
     * Returns whether a Java-property path addresses a serialized property of an {@linkplain #isOpaque
     * opaque} type, whose content has no declared properties.
     *
     * @param rootType the type the path is rooted at
     * @param javaPath the dot-notation path of Java property names
     * @return {@code true} when every segment resolves and the last one is opaque
     * @since 3.0.0
     */
    public boolean isOpaqueProperty(Class<?> rootType, String javaPath) {
        JavaType currentType = objectMapper.constructType(rootType);
        for (String part : javaPath.split("\\.")) {
            PropertyMeta meta = jsonNames(rawContentClass(currentType), true).get(part);
            if (meta == null) {
                return false;
            }
            currentType = meta.type();
        }
        return isOpaque(unwrapElements(currentType));
    }

    private static void appendSegment(StringBuilder path, String segment) {
        if (!path.isEmpty()) {
            path.append('.');
        }
        path.append(segment);
    }

    private Map<String, PropertyMeta> jsonNames(Class<?> beanClass, boolean forSerialization) {
        Map<Class<?>, Map<String, PropertyMeta>> cache = forSerialization ? serializationNames : deserializationNames;
        return cache.computeIfAbsent(beanClass, type -> introspectJsonNames(type, forSerialization));
    }

    private Map<String, PropertyMeta> introspectJsonNames(Class<?> beanClass, boolean forSerialization) {
        // Forward: Java internal name -> JSON name. Only properties Jackson would actually write (getter or
        // field left after access filtering) belong to the serialization view: a WRITE_ONLY property is
        // still listed by the introspector but never appears in the output.
        Map<String, PropertyMeta> names = new HashMap<>();
        for (BeanPropertyDefinition property : introspect(beanClass, forSerialization)) {
            if (forSerialization && !property.couldSerialize()) {
                continue;
            }
            names.put(property.getInternalName(), new PropertyMeta(property.getName(), property.getPrimaryType()));
        }
        return names;
    }

    private Map<String, PropertyMeta> javaNames(Class<?> beanClass) {
        return javaNames.computeIfAbsent(beanClass, this::introspectJavaNames);
    }

    private Map<String, PropertyMeta> introspectJavaNames(Class<?> beanClass) {
        // Reverse: JSON name -> Java internal name, in three precedence tiers so that a wire name always
        // wins over a Java name that happens to spell the same:
        //   1. JSON names of both views (the deserialization view wins on conflict), so renamed fields
        //      resolve regardless of read-only / write-only access;
        //   2. Java internal names of the same properties, so a filter already using them keeps working;
        //   3. names of the declared fields Jackson does not expose (e.g. @JsonIgnore), so server-side
        //      filters and in-process callers addressing them by Java name keep working too.
        List<BeanPropertyDefinition> properties = new ArrayList<>(introspect(beanClass, false));
        properties.addAll(introspect(beanClass, true));
        Map<String, PropertyMeta> names = new HashMap<>();
        for (BeanPropertyDefinition property : properties) {
            names.putIfAbsent(property.getName(), meta(property));
        }
        for (BeanPropertyDefinition property : properties) {
            names.putIfAbsent(property.getInternalName(), meta(property));
        }
        for (Class<?> type = beanClass; type != null && type != Object.class; type = type.getSuperclass()) {
            for (Field field : type.getDeclaredFields()) {
                if (!Modifier.isStatic(field.getModifiers()) && !field.isSynthetic()) {
                    names.putIfAbsent(field.getName(),
                        new PropertyMeta(field.getName(), objectMapper.constructType(field.getGenericType())));
                }
            }
        }
        return names;
    }

    private static PropertyMeta meta(BeanPropertyDefinition property) {
        return new PropertyMeta(property.getInternalName(), property.getPrimaryType());
    }

    private List<BeanPropertyDefinition> introspect(Class<?> beanClass, boolean forSerialization) {
        JavaType type = objectMapper.constructType(beanClass);
        BeanDescription description = forSerialization
            ? introspector(objectMapper.serializationConfig()).introspectForSerialization(
            type, classAnnotations(beanClass, true))
            : introspector(objectMapper.deserializationConfig()).introspectForDeserialization(
            type, classAnnotations(beanClass, false));
        return description.findProperties();
    }

    private ClassIntrospector introspector(MapperConfig<?> config) {
        return config.classIntrospectorInstance().forOperation(config);
    }

    private AnnotatedClass classAnnotations(Class<?> beanClass, boolean forSerialization) {
        MapperConfig<?> config = forSerialization
            ? objectMapper.serializationConfig()
            : objectMapper.deserializationConfig();
        return introspector(config).introspectClassAnnotations(objectMapper.constructType(beanClass));
    }

    /**
     * Unwraps container types (collections, arrays, maps) to the raw class of their content.
     */
    private Class<?> rawContentClass(JavaType type) {
        JavaType current = type;
        while (current.isContainerType()) {
            current = current.getContentType();
        }
        return current.getRawClass();
    }

    // ------------------------------------------------------------------------
    // Path-walking rules, shared with every component that walks a field path segment by segment
    // (the strict filter rewrite, the RBAC filter-field checks) so that they cannot drift apart.
    // ------------------------------------------------------------------------

    /**
     * Returns whether {@code segment} is a reference accessor a backend may append to a property path
     * ({@code $id}, {@code $ref}, {@code $db}). Such a segment, and every segment after it, is never
     * checked against the bean.
     *
     * @param segment one dot-separated segment of a field path
     * @return {@code true} for a reference accessor segment
     * @since 2.0.0
     */
    public static boolean isReferenceKeySegment(String segment) {
        return REFERENCE_KEY_SEGMENTS.contains(segment);
    }

    /**
     * Unwraps collections and arrays, not maps, to their element type.
     *
     * @param type the declared type of the current property
     * @return the element type, or {@code type} itself when it is not a collection or array
     * @since 2.0.0
     */
    public static JavaType unwrapElements(JavaType type) {
        JavaType current = type;
        while (current.isCollectionLikeType() || current.isArrayType()) {
            current = current.getContentType();
        }
        return current;
    }

    /**
     * Returns whether {@code element} has no introspectable properties: a map, {@code Object}, or a raw
     * JSON tree.
     *
     * @param element the element-unwrapped type a segment is applied to
     * @return {@code true} when the type has no introspectable properties
     * @since 2.0.0
     */
    public static boolean isOpaque(JavaType element) {
        Class<?> raw = element.getRawClass();
        return element.isMapLikeType() || Object.class.equals(raw) || JsonNode.class.isAssignableFrom(raw);
    }

    /**
     * Returns whether {@code element} is a scalar type, with no addressable sub-properties.
     *
     * @param element the element-unwrapped type a segment is applied to
     * @return {@code true} for a scalar type
     * @since 2.0.0
     */
    public static boolean isLeaf(JavaType element) {
        return SIMPLE_TYPES.test(element.getRawClass());
    }

    /**
     * A resolved property's target name together with its declared type.
     */
    private record PropertyMeta(String name, JavaType type) {
    }
}
