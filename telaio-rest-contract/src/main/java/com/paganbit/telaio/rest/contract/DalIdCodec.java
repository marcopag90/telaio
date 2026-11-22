package com.paganbit.telaio.rest.contract;

import com.paganbit.telaio.introspection.DefaultSimpleTypePredicate;
import tools.jackson.databind.ObjectMapper;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Objects;
import java.util.function.Predicate;

/**
 * Encodes and decodes entity IDs to and from the {@code {id}} path segment.
 *
 * <p>An ID of a simple type travels as its string form; any other ID travels as the URL-safe,
 * unpadded Base64 of its JSON serialization.</p>
 *
 * @author Marco Pagan
 * @since 1.1.0
 */
public final class DalIdCodec {

    private final ObjectMapper objectMapper;

    private final Predicate<Class<?>> simpleTypePredicate;

    /**
     * Creates a codec with the default simple-type classification.
     *
     * @param objectMapper the mapper that serializes and deserializes IDs
     */
    public DalIdCodec(ObjectMapper objectMapper) {
        this(objectMapper, new DefaultSimpleTypePredicate());
    }

    /**
     * Creates a codec with the given simple-type classification.
     *
     * @param objectMapper        the mapper that serializes and deserializes IDs
     * @param simpleTypePredicate the classification deciding which IDs travel as their string form
     */
    public DalIdCodec(ObjectMapper objectMapper, Predicate<Class<?>> simpleTypePredicate) {
        this.objectMapper = Objects.requireNonNull(objectMapper, "objectMapper must not be null");
        this.simpleTypePredicate =
            Objects.requireNonNull(simpleTypePredicate, "simpleTypePredicate must not be null");
    }

    /**
     * Encodes an ID into its path-segment form.
     *
     * @param id     the ID, not {@code null}
     * @param idType the declared ID type, which decides the encoding
     * @return the path segment
     * @throws DalIdCodecException if the ID cannot be serialized
     */
    public String encode(Object id, Class<?> idType) {
        Objects.requireNonNull(id, "id must not be null");
        Objects.requireNonNull(idType, "idType must not be null");
        try {
            if (!simpleTypePredicate.test(idType)) {
                String json = objectMapper.writeValueAsString(id);
                return Base64.getUrlEncoder().withoutPadding()
                    .encodeToString(json.getBytes(StandardCharsets.UTF_8));
            }
            return Objects.requireNonNull(objectMapper.convertValue(id, String.class));
        } catch (RuntimeException e) {
            // The value itself stays out of the message (it may be sensitive or hostile and can
            // end up in logs); the cause chain carries the specifics.
            throw new DalIdCodecException(
                "Failed to encode ID of type %s".formatted(idType.getName()), e);
        }
    }

    /**
     * Decodes a path segment into an ID of the declared type.
     *
     * @param rawId  the path segment, not {@code null}
     * @param idType the declared ID type, which decides the decoding
     * @return the ID
     * @throws DalIdCodecException if the segment is malformed or cannot be deserialized into
     *                             {@code idType}
     */
    public Object decode(String rawId, Class<?> idType) {
        Objects.requireNonNull(rawId, "rawId must not be null");
        Objects.requireNonNull(idType, "idType must not be null");
        if (!simpleTypePredicate.test(idType)) {
            String decodedJson = decodeFromBase64(rawId);
            try {
                return objectMapper.readValue(decodedJson, objectMapper.constructType(idType));
            } catch (RuntimeException e) {
                throw new DalIdCodecException("Failed to deserialize composite ID into %s"
                    .formatted(idType.getName()), e);
            }
        }
        try {
            return objectMapper.convertValue(rawId, objectMapper.constructType(idType));
        } catch (RuntimeException e) {
            // The raw segment is caller/attacker-controlled: keep it out of the message
            // (log-forging, sensitivity); the cause chain carries the specifics.
            throw new DalIdCodecException(
                "Failed to convert ID segment (length %d) into %s"
                    .formatted(rawId.length(), idType.getName()), e);
        }
    }

    private static String decodeFromBase64(String rawId) {
        try {
            byte[] decodedBytes = Base64.getUrlDecoder().decode(rawId);
            return new String(decodedBytes, StandardCharsets.UTF_8);
        } catch (IllegalArgumentException e) {
            throw new DalIdCodecException(
                "Failed to decode composite ID from Base64 (length %d)".formatted(rawId.length()), e);
        }
    }
}
