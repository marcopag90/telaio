package com.paganbit.telaio.rest.contract;

import com.fasterxml.jackson.annotation.JsonValue;
import com.paganbit.telaio.introspection.DefaultSimpleTypePredicate;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.Month;
import java.util.Base64;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link DalIdCodec}: simple and contributed IDs travel as their string form, other IDs as
 * URL-safe unpadded Base64 of JSON, both round-trip, and a malformed or unserializable segment fails with
 * DalIdCodecException.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class DalIdCodecTest {

    record CompositeId(String language, String code) {
    }

    private final ObjectMapper objectMapper = JsonMapper.builder().build();
    private final DalIdCodec codec = new DalIdCodec(objectMapper);

    @Test
    void encode_withSimpleId_writesTheStringForm() {
        assertThat(codec.encode(42L, Long.class)).isEqualTo("42");
        assertThat(codec.encode("abc", String.class)).isEqualTo("abc");

        UUID uuid = UUID.fromString("123e4567-e89b-12d3-a456-426614174000");
        assertThat(codec.encode(uuid, UUID.class)).isEqualTo(uuid.toString());
    }

    @Test
    void codec_withSimpleId_roundTrips() {
        assertThat(codec.decode(codec.encode(42L, Long.class), Long.class)).isEqualTo(42L);
        assertThat(codec.decode(codec.encode("abc", String.class), String.class)).isEqualTo("abc");

        UUID uuid = UUID.randomUUID();
        assertThat(codec.decode(codec.encode(uuid, UUID.class), UUID.class)).isEqualTo(uuid);
    }

    @Test
    void codec_withTemporalId_roundTrips() {
        LocalDate date = LocalDate.of(2026, Month.JULY, 13);
        assertThat(codec.decode(codec.encode(date, LocalDate.class), LocalDate.class)).isEqualTo(date);
    }

    @Test
    void codec_withCompositeId_roundTrips() {
        CompositeId id = new CompositeId("it", "GREETING");
        assertThat(codec.decode(codec.encode(id, CompositeId.class), CompositeId.class)).isEqualTo(id);
    }

    @Test
    void encode_withCompositeId_writesUrlSafeUnpaddedBase64Json() {
        CompositeId id = new CompositeId("it", "GREETING");
        String encoded = codec.encode(id, CompositeId.class);

        assertThat(encoded).doesNotContain("=", "+", "/");
        // Must be decodable with the exact decoder the server uses.
        String json = new String(Base64.getUrlDecoder().decode(encoded), StandardCharsets.UTF_8);
        assertThat(objectMapper.readValue(json, CompositeId.class)).isEqualTo(id);
    }

    @Test
    void encode_withContributedSimpleType_writesTheStringForm() {
        DalIdCodec contributedCodec = new DalIdCodec(objectMapper, new DefaultSimpleTypePredicate(Set.of(HexId.class)));
        HexId id = new HexId("0a1b2c");

        assertThat(contributedCodec.encode(id, HexId.class)).isEqualTo("0a1b2c");
        assertThat(contributedCodec.decode("0a1b2c", HexId.class)).isEqualTo(id);
    }

    @Test
    void encode_withUncontributedType_treatsItAsComplex() {
        String encoded = codec.encode(new HexId("0a1b2c"), HexId.class);

        String json = new String(Base64.getUrlDecoder().decode(encoded), StandardCharsets.UTF_8);
        assertThat(json).isEqualTo("\"0a1b2c\"");
    }

    @Test
    void decode_withMalformedBase64_throwsCodecException() {
        assertThatThrownBy(() -> codec.decode("not-valid-base64!!!", CompositeId.class))
            .isInstanceOf(DalIdCodecException.class)
            .hasMessageContaining("Base64");
    }

    @Test
    void decode_withUnserializableSegment_throwsCodecException() {
        assertThatThrownBy(() -> codec.decode("abc", Long.class))
            .isInstanceOf(DalIdCodecException.class);
    }

    @Test
    void encode_withUnserializableId_throwsCodecException() {
        // A complex id whose accessor throws while Jackson serializes it: the value never
        // reaches the message (it may be sensitive), only the declared type does.
        ExplodingId id = new ExplodingId("x");
        assertThatThrownBy(() -> codec.encode(id, ExplodingId.class))
            .isInstanceOf(DalIdCodecException.class)
            .hasMessageContaining("encode")
            .hasMessageContaining(ExplodingId.class.getName());
    }

    @Test
    void decode_withWrongJsonShape_throwsCodecException() {
        // Well-formed Base64, but the decoded JSON does not map onto the composite type.
        String encoded = Base64.getUrlEncoder().withoutPadding()
            .encodeToString("[1,2,3]".getBytes(StandardCharsets.UTF_8));

        assertThatThrownBy(() -> codec.decode(encoded, CompositeId.class))
            .isInstanceOf(DalIdCodecException.class)
            .hasMessageContaining("composite");
    }

    /**
     * A string-shaped id used to exercise the contributed simple-type classification.
     */
    record HexId(@JsonValue String value) {
    }

    /**
     * A complex (record) id whose accessor throws while Jackson serializes it.
     */
    record ExplodingId(String code) {
        @Override
        public String code() {
            throw new IllegalStateException("cannot read id component");
        }
    }
}
