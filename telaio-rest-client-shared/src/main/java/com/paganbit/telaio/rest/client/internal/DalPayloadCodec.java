package com.paganbit.telaio.rest.client.internal;

import com.paganbit.telaio.rest.client.DalPage;
import com.paganbit.telaio.rest.client.exception.DalClientMalformedResponseException;
import org.jspecify.annotations.Nullable;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.cfg.JsonNodeFeature;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

import java.util.*;

/**
 * Converts the request payloads and the response bodies of the DAL API v1 with a mapper pinned for the
 * wire contract.
 *
 * <p>Deserialization is lenient: unknown members, missing creator properties, and null primitives are
 * tolerated. A {@link Map} payload keeps its {@code null} values at every {@link Map} or collection level;
 * any other object, nested or not, has its {@code null} members dropped.</p>
 *
 * @author Marco Pagan
 * @since 1.1.0
 */
public final class DalPayloadCodec {

    private final ObjectMapper objectMapper;

    /**
     * Creates the codec, deriving the pinned mapper from the given one.
     *
     * @param objectMapper the mapper whose modules and configuration are retained
     */
    public DalPayloadCodec(ObjectMapper objectMapper) {
        Objects.requireNonNull(objectMapper, "objectMapper must not be null");
        this.objectMapper = objectMapper.rebuild()
            .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
            .disable(DeserializationFeature.FAIL_ON_NULL_FOR_PRIMITIVES)
            // Pinned although it is Jackson's current default: RBAC-stripped members must bind
            // record DTOs regardless of a future default flip or host configuration.
            .disable(DeserializationFeature.FAIL_ON_MISSING_CREATOR_PROPERTIES)
            // The Map null-set contract (merge-patch "set to null") must survive any host
            // inclusion configuration when the payload tree is written.
            .enable(JsonNodeFeature.WRITE_NULL_PROPERTIES)
            .build();
    }

    /**
     * Returns the pinned mapper.
     *
     * @return the mapper
     */
    public ObjectMapper mapper() {
        return objectMapper;
    }

    /**
     * Serializes a payload to its wire JSON.
     *
     * @param input the payload, a {@link Map} or any other object
     * @return the JSON
     */
    public String toWireJson(Object input) {
        Objects.requireNonNull(input, "input must not be null");
        JsonNode tree;
        if (input instanceof Map<?, ?> map) {
            tree = mapToNodePreservingNulls(map);
        } else {
            tree = objectMapper.valueToTree(input);
            stripNullMembers(tree);
        }
        return objectMapper.writeValueAsString(tree);
    }

    /**
     * Deserializes an entity node.
     *
     * @param node       the node
     * @param entityType the entity type
     * @param <E>        the entity type
     * @return the entity
     */
    public <E> E toEntity(JsonNode node, Class<E> entityType) {
        return objectMapper.treeToValue(node, entityType);
    }

    /**
     * Deserializes a {@code PagedModel} body into a {@link DalPage}.
     *
     * @param root       the body, or {@code null}
     * @param entityType the entity type
     * @param <E>        the entity type
     * @return the page
     * @throws DalClientMalformedResponseException when the body is not a page
     */
    public <E> DalPage<E> toPage(@Nullable JsonNode root, Class<E> entityType) {
        if (root == null || !root.path("content").isArray() || !root.path("page").isObject()) {
            throw new DalClientMalformedResponseException(
                "The response is not a DAL API v1 page (missing 'content' array or 'page' metadata)");
        }
        List<E> content = root.path("content").valueStream()
            .map(element -> toEntity(element, entityType))
            .toList();
        DalPage.Metadata metadata = objectMapper.treeToValue(root.path("page"), DalPage.Metadata.class);
        return new DalPage<>(content, metadata);
    }

    private ObjectNode mapToNodePreservingNulls(Map<?, ?> map) {
        ObjectNode node = objectMapper.createObjectNode();
        map.forEach((key, value) -> {
            String member = String.valueOf(key);
            if (value == null) {
                node.putNull(member);
            } else {
                node.set(member, valueToNode(value));
            }
        });
        return node;
    }

    private JsonNode valueToNode(Object value) {
        if (value instanceof Map<?, ?> map) {
            return mapToNodePreservingNulls(map);
        }
        if (value instanceof Collection<?> collection) {
            ArrayNode array = objectMapper.createArrayNode();
            for (Object element : collection) {
                if (element == null) {
                    array.addNull();
                } else {
                    array.add(valueToNode(element));
                }
            }
            return array;
        }
        // Leaf values (scalars or nested DTOs) follow the DTO rule: nulls dropped.
        JsonNode node = objectMapper.valueToTree(value);
        stripNullMembers(node);
        return node;
    }

    private static void stripNullMembers(JsonNode node) {
        if (node instanceof ObjectNode objectNode) {
            List<String> nullMembers = new ArrayList<>();
            objectNode.properties().forEach(property -> {
                if (property.getValue().isNull()) {
                    nullMembers.add(property.getKey());
                } else {
                    stripNullMembers(property.getValue());
                }
            });
            nullMembers.forEach(objectNode::remove);
        } else if (node instanceof ArrayNode arrayNode) {
            arrayNode.forEach(DalPayloadCodec::stripNullMembers);
        }
    }
}
