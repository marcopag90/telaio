package com.paganbit.telaio.core.json;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Getter;
import lombok.Setter;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.json.JsonMapper;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for {@link JsonPropertyPathResolver}: forward and reverse translation of property paths, renames
 * and naming strategies, nested, collection, and array paths, and the strict reverse resolution rules.
 */
class JsonPropertyPathResolverTest {

    private final ObjectMapper objectMapper = JsonMapper.builder().build();
    private final JsonPropertyPathResolver resolver = new JsonPropertyPathResolver(objectMapper);

    @Test
    void toJsonPath_withRename_translatesIt() {
        assertEquals("full_name", resolver.toJsonPath(Person.class, "fullName", false));
        assertEquals("full_name", resolver.toJsonPath(Person.class, "fullName", true));
    }

    @Test
    void toJsonPath_withoutRename_passesThrough() {
        assertEquals("age", resolver.toJsonPath(Person.class, "age", false));
    }

    @Test
    void toJsonPath_withNestedPath_translatesThroughObjectAndCollection() {
        assertEquals("home.zip_code", resolver.toJsonPath(Person.class, "home.zipCode", false));
        // contacts is a List<Contact>; the element's renamed field must resolve
        assertEquals("contacts.email_address", resolver.toJsonPath(Person.class, "contacts.emailAddress", false));
    }

    @Test
    void toJsonPath_withUnresolvablePath_returnsNull() {
        assertNull(resolver.toJsonPath(Person.class, "doesNotExist", false));
        assertNull(resolver.toJsonPath(Person.class, "home.nope", false));
    }

    @Test
    void toJsonPath_honorsThePropertyNamingStrategy() {
        ObjectMapper snakeMapper = JsonMapper.builder()
            .propertyNamingStrategy(PropertyNamingStrategies.SNAKE_CASE)
            .build();
        JsonPropertyPathResolver snakeResolver = new JsonPropertyPathResolver(snakeMapper);

        assertEquals("first_name", snakeResolver.toJsonPath(Person.class, "firstName", true));
    }

    @Test
    void toJsonPaths_dropsTheUnresolvableAndTranslatesTheRest() {
        Set<String> result = resolver.toJsonPaths(Person.class, Set.of("fullName", "doesNotExist"), false);
        assertEquals(Set.of("full_name"), result);
    }

    @Test
    void toJavaPath_withRename_translatesBack() {
        assertEquals("fullName", resolver.toJavaPath(Person.class, "full_name"));
    }

    @Test
    void toJavaPath_withoutRename_passesThrough() {
        assertEquals("age", resolver.toJavaPath(Person.class, "age"));
    }

    @Test
    void toJavaPath_withJavaName_leavesItUnchanged() {
        // A client filtering by the Java attribute name must keep working (no regression).
        assertEquals("fullName", resolver.toJavaPath(Person.class, "fullName"));
    }

    @Test
    void toJavaPath_withUnknownSegment_leavesItUnchanged() {
        assertEquals("bogus", resolver.toJavaPath(Person.class, "bogus"));
        // First segment resolves, the unknown tail passes through verbatim.
        assertEquals("home.nope", resolver.toJavaPath(Person.class, "home.nope"));
    }

    @Test
    void resolveJavaPath_withUnknownSegmentOnBeanType_reportsIt() {
        JsonPropertyPathResolver.JavaPathResolution root = resolver.resolveJavaPath(Person.class, "bogus");
        assertFalse(root.resolved());
        assertEquals("bogus", root.unresolvedSegment());
        assertEquals("bogus", root.javaPath());

        JsonPropertyPathResolver.JavaPathResolution nested = resolver.resolveJavaPath(Person.class, "home.nope");
        assertFalse(nested.resolved());
        assertEquals("nope", nested.unresolvedSegment());
        // The resolvable prefix is still translated; the unknown tail passes through verbatim.
        assertEquals("home.nope", nested.javaPath());

        JsonPropertyPathResolver.JavaPathResolution element =
            resolver.resolveJavaPath(Person.class, "contacts.phone.number");
        assertEquals("phone", element.unresolvedSegment());
    }

    @Test
    void resolveJavaPath_acceptsJsonAndJavaNames() {
        assertEquals("fullName", resolver.resolveJavaPath(Person.class, "full_name").javaPath());
        JsonPropertyPathResolver.JavaPathResolution javaName = resolver.resolveJavaPath(Person.class, "fullName");
        assertTrue(javaName.resolved());
        assertEquals("fullName", javaName.javaPath());
        assertEquals("home.zipCode", resolver.resolveJavaPath(Person.class, "home.zipCode").javaPath());
    }

    @Test
    void resolveJavaPath_stopsCheckingAfterMapObjectOrJsonNode() {
        // Map keys are dynamic: anything after the map passes through unchecked.
        JsonPropertyPathResolver.JavaPathResolution map = resolver.resolveJavaPath(Person.class, "attributes.color");
        assertTrue(map.resolved());
        assertEquals("attributes.color", map.javaPath());
        assertTrue(resolver.resolveJavaPath(Person.class, "attributes.color.shade").resolved());
        // Object and JsonNode carry no introspectable shape either.
        assertTrue(resolver.resolveJavaPath(Person.class, "payload.anything").resolved());
        assertTrue(resolver.resolveJavaPath(Person.class, "raw.deep.key").resolved());
        // A renamed map property is still translated before the opaque part.
        assertEquals("extraAttributes.k", resolver.resolveJavaPath(Person.class, "extra_attributes.k").javaPath());
    }

    @Test
    void isOpaqueProperty_isTrueForMapObjectAndJsonNodeProperties() {
        assertTrue(resolver.isOpaqueProperty(Person.class, "attributes"));
        assertTrue(resolver.isOpaqueProperty(Person.class, "payload"));
        assertTrue(resolver.isOpaqueProperty(Person.class, "raw"));
        assertFalse(resolver.isOpaqueProperty(Person.class, "home"));
        assertFalse(resolver.isOpaqueProperty(Person.class, "age"));
        assertFalse(resolver.isOpaqueProperty(Person.class, "unknown"));
        assertFalse(resolver.isOpaqueProperty(Person.class, "attributes.color"));
    }

    @Test
    void isOpaqueProperty_walksNestedPathsUnderJavaNames() {
        // A renamed map is addressed by its Java name; the walk resolves every segment of a nested path.
        assertTrue(resolver.isOpaqueProperty(Person.class, "extraAttributes"));
        assertFalse(resolver.isOpaqueProperty(Person.class, "extra_attributes"));
        assertFalse(resolver.isOpaqueProperty(Person.class, "home.zipCode"));
        assertFalse(resolver.isOpaqueProperty(Person.class, "contacts"));
        // A property Jackson never serializes is not part of the response, opaque or not.
        assertFalse(resolver.isOpaqueProperty(Person.class, "secret"));
    }

    @Test
    void resolveJavaPath_passesReferenceKeysAndRejectsOtherDollarSegments() {
        // Reference accessors (the keys of a stored document reference) are never checked against the bean.
        for (String key : List.of("$id", "$ref", "$db")) {
            JsonPropertyPathResolver.JavaPathResolution ref = resolver.resolveJavaPath(Person.class, "home." + key);
            assertTrue(ref.resolved());
            assertEquals("home." + key, ref.javaPath());
        }
        // Any other $-segment is just an unknown field.
        assertEquals("$x", resolver.resolveJavaPath(Person.class, "home.$x").unresolvedSegment());
    }

    @Test
    void resolveJavaPath_withSegmentOnScalar_rejectsIt() {
        JsonPropertyPathResolver.JavaPathResolution scalar = resolver.resolveJavaPath(Person.class, "age.digits");
        assertFalse(scalar.resolved());
        assertEquals("digits", scalar.unresolvedSegment());
        assertEquals("length", resolver.resolveJavaPath(Person.class, "full_name.length").unresolvedSegment());
        // JDK value types expose getters (UUID#getLeastSignificantBits, Instant#getNano) but are leaves.
        assertEquals("leastSignificantBits",
            resolver.resolveJavaPath(Person.class, "externalId.leastSignificantBits").unresolvedSegment());
        assertEquals("nano", resolver.resolveJavaPath(Person.class, "createdAt.nano").unresolvedSegment());
        assertEquals("declaringClass",
            resolver.resolveJavaPath(Person.class, "kind.declaringClass").unresolvedSegment());
    }

    @Test
    void resolveJavaPath_acceptsTheJavaNameOfAPropertyJacksonDoesNotExpose() {
        // A @JsonIgnore'd field has no wire name, but server-side filters may still address it by Java name.
        JsonPropertyPathResolver.JavaPathResolution ignored = resolver.resolveJavaPath(Person.class, "secret");
        assertTrue(ignored.resolved());
        assertEquals("secret", ignored.javaPath());
    }

    @Test
    void resolveJavaPath_letsWireNamesWinOverJavaNamesSpelledTheSame() {
        // "id" is the wire name of externalRef and, at the same time, the Java name of the renamed id field:
        // the wire name must win regardless of Jackson's property iteration order.
        assertEquals("externalRef", resolver.resolveJavaPath(Aliased.class, "id").javaPath());
        assertEquals("id", resolver.resolveJavaPath(Aliased.class, "internal_id").javaPath());
        assertEquals("externalRef", resolver.resolveJavaPath(Aliased.class, "externalRef").javaPath());
    }

    @Test
    void toJavaPath_withNestedPath_translatesThroughObjectAndCollection() {
        assertEquals("home.zipCode", resolver.toJavaPath(Person.class, "home.zip_code"));
        assertEquals("contacts.emailAddress", resolver.toJavaPath(Person.class, "contacts.email_address"));
    }

    @Test
    void toJavaPath_honorsThePropertyNamingStrategy() {
        ObjectMapper snakeMapper = JsonMapper.builder()
            .propertyNamingStrategy(PropertyNamingStrategies.SNAKE_CASE)
            .build();
        JsonPropertyPathResolver snakeResolver = new JsonPropertyPathResolver(snakeMapper);

        assertEquals("firstName", snakeResolver.toJavaPath(Person.class, "first_name"));
    }

    @Test
    void toJsonPath_withNestedPath_translatesThroughArray() {
        // pastContacts is a Contact[]: arrays unwrap to their element type like collections do.
        assertEquals("pastContacts.email_address",
            resolver.toJsonPath(Person.class, "pastContacts.emailAddress", false));
        assertEquals("pastContacts.emailAddress", resolver.toJavaPath(Person.class, "pastContacts.email_address"));
    }

    @Test
    void resolveJavaPath_ignoresStaticFields() {
        // A static constant is neither a Jackson property nor a per-instance field: it never resolves.
        JsonPropertyPathResolver.JavaPathResolution constant = resolver.resolveJavaPath(Person.class, "KIND_PREFIX");
        assertFalse(constant.resolved());
        assertEquals("KIND_PREFIX", constant.unresolvedSegment());
    }

    @Test
    void resolveJavaPath_seesInheritedProperties() {
        // Jackson-exposed and @JsonIgnore'd fields declared on a superclass are both addressable.
        assertEquals("fullName", resolver.resolveJavaPath(Employee.class, "full_name").javaPath());
        assertEquals("secret", resolver.resolveJavaPath(Employee.class, "secret").javaPath());
        assertEquals("badge", resolver.resolveJavaPath(Employee.class, "badge").javaPath());
        assertEquals("home.zipCode", resolver.toJavaPath(Employee.class, "home.zip_code"));
    }

    @Test
    void toJsonPath_withWriteOnlyProperty_resolvesItForDeserializationOnly() {
        assertNull(resolver.toJsonPath(Credentials.class, "password", true));
        assertEquals("password", resolver.toJsonPath(Credentials.class, "password", false));
        assertEquals("username", resolver.toJsonPath(Credentials.class, "username", true));
    }

    @Test
    void resolveJavaPath_onInterfaceType_resolvesItsProperties() {
        assertEquals("label", resolver.resolveJavaPath(Labeled.class, "label").javaPath());
    }

    @Test
    void resolveJavaPath_ignoresSyntheticFields() {
        assertTrue(resolver.resolveJavaPath(InnerBean.class, "name").resolved());
        assertFalse(resolver.resolveJavaPath(InnerBean.class, "this$0").resolved());
    }

    @Getter
    @Setter
    private static class Person {
        @JsonProperty("full_name")
        private String fullName;
        private String firstName;
        private int age;
        private Address home;
        private List<Contact> contacts;
        private Contact[] pastContacts;
        private Map<String, String> attributes;
        @JsonProperty("extra_attributes")
        private Map<String, Object> extraAttributes;
        private Object payload;
        private JsonNode raw;
        private UUID externalId;
        private Instant createdAt;
        private Kind kind;
        @JsonIgnore
        private String secret;
        private static final String KIND_PREFIX = "kind-";
    }

    enum Kind {A, B}

    @Getter
    @Setter
    private static class Employee extends Person {
        private String badge;
    }

    @Getter
    @Setter
    private static class Aliased {
        @JsonProperty("internal_id")
        private Long id;
        @JsonProperty("id")
        private String externalRef;
    }

    @Getter
    @Setter
    private static class Address {
        @JsonProperty("zip_code")
        private String zipCode;
    }

    @Getter
    @Setter
    private static class Contact {
        @JsonProperty("email_address")
        private String emailAddress;
    }

    @Getter
    @Setter
    private static class Credentials {
        private String username;
        @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
        private String password;
    }

    private interface Labeled {
        String getLabel();
    }

    /**
     * Inner (non-static) class: reading the enclosing instance keeps its synthetic {@code this$0} field.
     */
    @Getter
    @Setter
    private class InnerBean {
        private String name;

        @SuppressWarnings("unused")
        private ObjectMapper enclosingMapper() {
            return objectMapper;
        }
    }
}
