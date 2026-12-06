package com.paganbit.telaio.security.adapter;

import com.paganbit.telaio.core.adapter.DalOperationType;
import com.paganbit.telaio.core.json.JsonPropertyPathResolver;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.GenericTypeResolver;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.util.CollectionUtils;
import org.springframework.util.function.SingletonSupplier;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

import java.util.*;
import java.util.function.Supplier;
import java.util.stream.Collectors;

/**
 * {@link DalRbacAdapter} based on {@link GrantedAuthority} and per-role maps of readable and writable
 * property paths.
 *
 * <p>A subclass implements {@link #readableFieldsByRole()} and {@link #writableFieldsByRole()}, and may
 * override the per-operation hooks, which default to those two. Paths are dot-notation Java property
 * names; JSON renames are honored. A principal holding several authorities gets the union of their
 * paths. Each map is read once per adapter instance.</p>
 *
 * <p>Output is returned as a pruned Jackson tree.
 * A granted property of an opaque type (a map, {@code Object},
 * or a JSON tree) is returned whole, since its content has no declared properties to grant.</p>
 *
 * @param <T> the entity type
 * @author Marco Pagan
 * @since 1.0.0
 */
@SuppressWarnings({"squid:S3776"})
public abstract class PropertyBasedDalRbacAdapter<T> implements DalRbacAdapter<T> {

    /**
     * Returns the readable paths of each role, applied to every result.
     *
     * @return the paths, as dot-notation Java names, keyed by authority
     */
    protected abstract Map<GrantedAuthority, Set<String>> readableFieldsByRole();

    /**
     * Returns the writable paths of each role, applied to create and update payloads.
     *
     * @return the paths, as dot-notation Java names, keyed by authority
     */
    protected abstract Map<GrantedAuthority, Set<String>> writableFieldsByRole();

    /**
     * Returns the writable paths of each role for create payloads.
     *
     * @return the paths; by default {@link #writableFieldsByRole()}
     */
    protected Map<GrantedAuthority, Set<String>> createWritableFieldsByRole() {
        return writableFields.get();
    }

    /**
     * Returns the writable paths of each role for update payloads.
     *
     * @return the paths; by default {@link #writableFieldsByRole()}
     */
    protected Map<GrantedAuthority, Set<String>> updateWritableFieldsByRole() {
        return writableFields.get();
    }

    /**
     * Returns the readable paths of each role for the create result.
     *
     * @return the paths; by default {@link #readableFieldsByRole()}
     */
    protected Map<GrantedAuthority, Set<String>> createReadableFieldsByRole() {
        return readableFields.get();
    }

    /**
     * Returns the readable paths of each role for read and read-one results.
     *
     * @return the paths; by default {@link #readableFieldsByRole()}
     */
    protected Map<GrantedAuthority, Set<String>> readReadableFieldsByRole() {
        return readableFields.get();
    }

    /**
     * Returns the readable paths of each role for the update result.
     *
     * @return the paths; by default {@link #readableFieldsByRole()}
     */
    protected Map<GrantedAuthority, Set<String>> updateReadableFieldsByRole() {
        return readableFields.get();
    }

    private final Supplier<Map<GrantedAuthority, Set<String>>> readableFields =
        SingletonSupplier.of(this::readableFieldsByRole);
    private final Supplier<Map<GrantedAuthority, Set<String>>> writableFields =
        SingletonSupplier.of(this::writableFieldsByRole);
    private final Supplier<Map<GrantedAuthority, Set<String>>> createWritable =
        SingletonSupplier.of(this::createWritableFieldsByRole);
    private final Supplier<Map<GrantedAuthority, Set<String>>> updateWritable =
        SingletonSupplier.of(this::updateWritableFieldsByRole);
    private final Supplier<Map<GrantedAuthority, Set<String>>> createReadable =
        SingletonSupplier.of(this::createReadableFieldsByRole);
    private final Supplier<Map<GrantedAuthority, Set<String>>> readReadable =
        SingletonSupplier.of(this::readReadableFieldsByRole);
    private final Supplier<Map<GrantedAuthority, Set<String>>> updateReadable =
        SingletonSupplier.of(this::updateReadableFieldsByRole);

    /**
     * The entity type, resolved from the subclass's type argument.
     */
    private final Class<T> exposedType = resolveExposedType();

    private ObjectMapper objectMapper = JsonMapper.builder().build();

    private JsonPropertyPathResolver pathResolver = new JsonPropertyPathResolver(objectMapper);

    /**
     * Sets the mapper that builds the output tree.
     *
     * @param objectMapper the application mapper
     */
    @Autowired
    public void setObjectMapper(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    /**
     * Sets the resolver that translates property paths to JSON names.
     *
     * @param pathResolver the resolver
     */
    @Autowired
    public void setPathResolver(JsonPropertyPathResolver pathResolver) {
        this.pathResolver = pathResolver;
    }

    @SuppressWarnings("unchecked")
    private Class<T> resolveExposedType() {
        Class<?>[] args = GenericTypeResolver.resolveTypeArguments(getClass(), PropertyBasedDalRbacAdapter.class);
        if (args == null || args.length < 1 || args[0] == null) {
            throw new IllegalStateException(
                "Unable to resolve the exposed entity type for " + getClass().getName());
        }
        return (Class<T>) args[0];
    }

    // ------------------------------------------------------------------------
    // Input filtering (writes)
    // ------------------------------------------------------------------------

    @Override
    public Map<String, Object> filterInput(DalOperationType op, Map<String, Object> input, Authentication auth) {
        Map<GrantedAuthority, Set<String>> map = switch (op) {
            case CREATE -> createWritable.get();
            case UPDATE -> updateWritable.get();
            default -> null; // input filtering applies to writes only
        };
        if (map == null) {
            return input;
        }
        Set<String> allowedJsonPaths = toJsonPaths(exposedType, resolveEffectiveFields(auth, map), false);
        return filterInputMap(input, allowedJsonPaths, "");
    }

    /**
     * Filters a payload to the allowed paths, descending into nested objects and lists of objects.
     *
     * @param input         the payload, keyed by JSON name
     * @param allowedFields the writable paths, as dot-notation JSON names
     * @param prefix        the path of {@code input} within the root payload; empty at the root
     * @return the filtered payload
     */
    protected Map<String, Object> filterInputMap(Map<String, Object> input, Set<String> allowedFields, String prefix) {
        if (CollectionUtils.isEmpty(input)) {
            return Collections.emptyMap();
        }
        Map<String, Object> result = new HashMap<>();
        for (Map.Entry<String, Object> entry : input.entrySet()) {
            String fieldPath = prefix.isEmpty() ? entry.getKey() : prefix + "." + entry.getKey();
            boolean exact = allowedFields.contains(fieldPath);
            boolean hasDescendant = hasDescendant(allowedFields, fieldPath);
            if (!exact && !hasDescendant) {
                continue;
            }
            Object value = entry.getValue();
            if (exact) {
                result.put(entry.getKey(), value);
            } else if (value instanceof Map<?, ?> nested) {
                Map<String, Object> filtered = filterInputMap(castToStringMap(nested), allowedFields, fieldPath);
                if (!filtered.isEmpty()) {
                    result.put(entry.getKey(), filtered);
                }
            } else if (value instanceof List<?> list) {
                List<Object> filtered = filterInputList(list, allowedFields, fieldPath);
                if (!filtered.isEmpty()) {
                    result.put(entry.getKey(), filtered);
                }
            }
        }
        return result;
    }

    private List<Object> filterInputList(List<?> list, Set<String> allowedFields, String fieldPath) {
        List<Object> result = new ArrayList<>();
        for (Object element : list) {
            if (element instanceof Map<?, ?> nested) {
                Map<String, Object> filtered = filterInputMap(castToStringMap(nested), allowedFields, fieldPath);
                if (!filtered.isEmpty()) {
                    result.add(filtered);
                }
            }
        }
        return result;
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> castToStringMap(Map<?, ?> map) {
        return (Map<String, Object>) map;
    }

    // ------------------------------------------------------------------------
    // Output filtering (responses)
    // ------------------------------------------------------------------------

    @Override
    public Object filterOutput(DalOperationType op, T entity, Authentication auth) {
        if (entity == null) {
            return null;
        }
        Map<GrantedAuthority, Set<String>> map = switch (op) {
            case CREATE -> createReadable.get();
            case UPDATE -> updateReadable.get();
            default -> readReadable.get();
        };
        return pruneOutput(entity, resolveEffectiveFields(auth, map));
    }

    /**
     * Prunes the Jackson tree of an entity to the allowed properties.
     *
     * @param entity            the entity to prune
     * @param allowedJavaFields the readable property paths, as Java names
     * @return the pruned tree
     */
    protected JsonNode pruneOutput(T entity, Set<String> allowedJavaFields) {
        Class<?> type = entity.getClass();
        try {
            JsonNode tree = objectMapper.valueToTree(entity);
            if (!(tree instanceof ObjectNode root)) {
                return tree;
            }
            Set<String> allowedJsonPaths = toJsonPaths(type, allowedJavaFields, true);
            Set<String> wholeJsonPaths = toJsonPaths(type, opaquePaths(type, allowedJavaFields), true);
            prune(root, allowedJsonPaths, wholeJsonPaths, "");
            return root;
        } catch (RuntimeException e) {
            throw new IllegalStateException("Failed to filter output for type " + type.getName(), e);
        }
    }

    private void prune(ObjectNode node, Set<String> allowedPaths, Set<String> wholePaths, String prefix) {
        for (String field : new ArrayList<>(node.propertyNames())) {
            String path = prefix.isEmpty() ? field : prefix + "." + field;
            if (wholePaths.contains(path)) {
                continue; // granted opaque value: kept as is
            }
            boolean exact = allowedPaths.contains(path);
            boolean hasDescendant = hasDescendant(allowedPaths, path);
            JsonNode child = node.get(field);
            if (child instanceof ObjectNode objectChild) {
                if (exact || hasDescendant) {
                    prune(objectChild, allowedPaths, wholePaths, path);
                    if (objectChild.isEmpty()) {
                        node.remove(field);
                    }
                } else {
                    node.remove(field);
                }
            } else if (child instanceof ArrayNode arrayChild) {
                if (exact || hasDescendant) {
                    pruneArray(arrayChild, allowedPaths, wholePaths, path);
                    if (arrayChild.isEmpty()) {
                        node.remove(field);
                    }
                } else {
                    node.remove(field);
                }
            } else if (!exact) {
                node.remove(field);
            }
        }
    }

    private void pruneArray(ArrayNode array, Set<String> allowedPaths, Set<String> wholePaths, String path) {
        for (JsonNode element : array) {
            if (element instanceof ObjectNode objectElement) {
                prune(objectElement, allowedPaths, wholePaths, path);
            }
        }
    }

    // ------------------------------------------------------------------------
    // Filter-field check (reads)
    // ------------------------------------------------------------------------

    /**
     * {@inheritDoc}
     *
     * <p>The path, under its JSON or Java name, must be a serialized property granted for read, exactly
     * or through a granted descendant. A grant on a parent does not extend to its children, except below a
     * granted property of an opaque type, which is returned whole. The accessors of a stored reference are
     * never filterable. An unresolvable path is denied.</p>
     */
    @Override
    public boolean canFilterOn(String fieldPath, Authentication auth) {
        final var resolvedJavaPath = pathResolver.resolveJavaPath(exposedType, fieldPath);
        if (!resolvedJavaPath.resolved()) {
            return false;
        }
        String javaPath = resolvedJavaPath.javaPath();
        Set<String> allowedJavaFields = resolveEffectiveFields(auth, readReadable.get());
        if (isBelowWholeProperty(allowedJavaFields, javaPath)) {
            return !hasReferenceKeySegment(javaPath);
        }
        if (pathResolver.toJsonPath(exposedType, javaPath, true) == null) {
            return false; // not part of the serialized form: the response never shows it
        }
        return allowedJavaFields.contains(javaPath) || hasDescendant(allowedJavaFields, javaPath);
    }

    /**
     * Returns whether the path lies below a granted property of an opaque type, which the response shows
     * whole.
     */
    private boolean isBelowWholeProperty(Set<String> allowedJavaFields, String javaPath) {
        for (String granted : allowedJavaFields) {
            if (javaPath.startsWith(granted + ".") && pathResolver.isOpaqueProperty(exposedType, granted)) {
                return true;
            }
        }
        return false;
    }

    private static boolean hasReferenceKeySegment(String javaPath) {
        for (String segment : javaPath.split("\\.")) {
            if (JsonPropertyPathResolver.isReferenceKeySegment(segment)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Returns the granted paths whose property is of an opaque type.
     */
    private Set<String> opaquePaths(Class<?> type, Set<String> allowedJavaFields) {
        Set<String> opaque = new HashSet<>();
        for (String granted : allowedJavaFields) {
            if (pathResolver.isOpaqueProperty(type, granted)) {
                opaque.add(granted);
            }
        }
        return opaque;
    }

    // ------------------------------------------------------------------------
    // Java-property -> JSON name translation
    // ------------------------------------------------------------------------

    /**
     * Translates Java property paths into JSON-name paths, dropping those that cannot be resolved.
     *
     * @param rootType         the type the paths are rooted at
     * @param javaPaths        the dot-notation paths of Java property names
     * @param forSerialization {@code true} for the serialization view, {@code false} for the
     *                         deserialization view
     * @return the resolvable paths, as JSON names
     */
    protected Set<String> toJsonPaths(Class<?> rootType, Set<String> javaPaths, boolean forSerialization) {
        return pathResolver.toJsonPaths(rootType, javaPaths, forSerialization);
    }

    // ------------------------------------------------------------------------
    // Effective-field resolution
    // ------------------------------------------------------------------------

    /**
     * Returns the readable paths of the given authentication for read and read-one results.
     *
     * @param auth the current authentication
     * @return the paths, as Java names; empty when none is granted
     */
    protected Set<String> getReadableFieldsFor(Authentication auth) {
        return resolveEffectiveFields(auth, readReadable.get());
    }

    /**
     * Returns the union of the paths granted to the authorities the authentication holds.
     *
     * @param auth     the current authentication, or {@code null}
     * @param fieldMap the per-role paths
     * @return the paths; empty when the authentication is {@code null} or holds no mapped authority
     */
    protected Set<String> resolveEffectiveFields(Authentication auth, Map<GrantedAuthority, Set<String>> fieldMap) {
        if (auth == null || fieldMap == null) {
            return Collections.emptySet();
        }
        return auth.getAuthorities().stream()
            .map(fieldMap::get)
            .filter(Objects::nonNull)
            .flatMap(Set::stream)
            .collect(Collectors.toSet());
    }

    private static boolean hasDescendant(Set<String> paths, String path) {
        String prefix = path + ".";
        for (String candidate : paths) {
            if (candidate.startsWith(prefix)) {
                return true;
            }
        }
        return false;
    }
}
