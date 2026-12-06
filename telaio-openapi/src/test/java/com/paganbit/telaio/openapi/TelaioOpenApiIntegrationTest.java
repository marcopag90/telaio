package com.paganbit.telaio.openapi;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Integration tests of the default document: the operations, responses, schemas, parameters, and tags of each
 * DAL, and the absence of the templated operations and of the DALs not exposed on REST.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK, classes = OpenApiTestApplication.class)
@AutoConfigureMockMvc
class TelaioOpenApiIntegrationTest {

    private static final String PRODUCTS = "/dal/v1/products";
    private static final String PRODUCT = "/dal/v1/products/{id}";
    private static final String ACCESS_DENIED = "Access denied";
    private static final String CONFLICT = "Concurrent modification of a versioned entity: re-read and retry";
    private static final String MALFORMED_ID = "Malformed resource identifier";
    private static final String DAL_OR_ENTITY_NOT_FOUND = "DAL service or entity not found";
    private static final String UNEXPECTED_ERROR = "Unexpected error";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper mapper;

    @Test
    void apiDocs_containTheOperationsOfEachDal() throws Exception {
        JsonNode paths = apiDocs().get("paths");

        assertThat(paths.has("/dal/v1/products")).isTrue();
        assertThat(paths.has("/dal/v1/products/{id}")).isTrue();
        assertThat(paths.has("/dal/v1/notes")).isTrue();
        assertThat(paths.has("/dal/v1/notes/{id}")).isTrue();

        // The generic templated operations springdoc derives from the dynamic controller are removed.
        assertThat(paths.has("/dal/v1/{dalName}")).isFalse();
        assertThat(paths.has("/dal/v1/{dalName}/{id}")).isFalse();
    }

    @Test
    void apiDocs_omitTheOperationsNotExposedByDalWeb() throws Exception {
        JsonNode paths = apiDocs().get("paths");

        // 'archives' is @DalWeb(operations = {READ, READ_ONE}): the two reads are documented, the writes
        // are structurally absent, read through the REST channel definition, not through core.
        assertThat(paths.get("/dal/v1/archives").has("get")).isTrue();
        assertThat(paths.get("/dal/v1/archives").has("post")).isFalse();
        assertThat(paths.get("/dal/v1/archives/{id}").has("get")).isTrue();
        assertThat(paths.get("/dal/v1/archives/{id}").has("patch")).isFalse();
        assertThat(paths.get("/dal/v1/archives/{id}").has("delete")).isFalse();
    }

    @Test
    void apiDocs_omitTheInternalAndUnexposedDals() throws Exception {
        JsonNode paths = apiDocs().get("paths");

        assertThat(paths.has("/dal/v1/ledgers")).isFalse();
        assertThat(paths.has("/dal/v1/ledgers/{id}")).isFalse();
        assertThat(paths.has("/dal/v1/vaults")).isFalse();
        assertThat(paths.has("/dal/v1/vaults/{id}")).isFalse();
    }

    @Test
    void apiDocs_registerTheEntityAndErrorSchemas() throws Exception {
        JsonNode schemas = apiDocs().get("components").get("schemas");

        assertThat(schemas.has("Product")).isTrue();
        assertThat(schemas.has("Note")).isTrue();
        assertThat(schemas.has("ProblemDetail")).isTrue();
        // Jackson @JsonProperty is honored end-to-end: the wire name, not the Java name.
        assertThat(schemas.get("Product").get("properties").has("cost_price")).isTrue();
        assertThat(schemas.get("Product").get("properties").has("costPrice")).isFalse();
    }

    @Test
    void apiDocs_exposeTheFilterPaginationAndIdParameters() throws Exception {
        JsonNode paths = apiDocs().get("paths");

        assertThat(parameterNames(paths.get("/dal/v1/products").get("get")))
            .contains("q", "page", "size", "sort");
        assertThat(parameterNames(paths.get("/dal/v1/products/{id}").get("get")))
            .contains("id");
    }

    @Test
    void apiDocs_tagTheOperationsPerCapitalizedDal() throws Exception {
        JsonNode tags = apiDocs()
            .get("paths").get("/dal/v1/products").get("post").get("tags");

        assertThat(tags.toString()).contains("Products").doesNotContain("\"products\"");
    }

    @Test
    void apiDocs_omitTheOrphanControllerTag() throws Exception {
        JsonNode tags = apiDocs().path("tags");

        // The dynamic controller's @Tag("DAL API v1") must not survive as an empty section.
        assertThat(tags.toString()).doesNotContain("DAL API v1");
    }

    @Test
    void apiDocs_markTheReadOnlyRelationAndTheWriteOnlyForeignKey() throws Exception {
        JsonNode order = apiDocs().get("components").get("schemas").get("Order").get("properties");

        // Served end-to-end: readOnly survives next to a $ref (relation), writeOnly on the FK.
        assertThat(order.get("customer").path("readOnly").asBoolean(false)).isTrue();
        assertThat(order.get("customerId").path("writeOnly").asBoolean(false)).isTrue();
    }

    static Stream<Arguments> operations() {
        return Stream.of(
            Arguments.of(PRODUCTS, "post", Map.of(
                "201", "Entity created",
                "400", "Validation failed",
                "403", ACCESS_DENIED,
                "404", "DAL service not found",
                "500", UNEXPECTED_ERROR)),
            Arguments.of(PRODUCTS, "get", Map.of(
                "200", "Page of entities",
                "400", "Malformed or inapplicable filter or sort",
                "403", ACCESS_DENIED,
                "404", "DAL service not found",
                "500", UNEXPECTED_ERROR)),
            Arguments.of(PRODUCT, "get", Map.of(
                "200", "Entity found",
                "400", MALFORMED_ID,
                "403", ACCESS_DENIED,
                "404", DAL_OR_ENTITY_NOT_FOUND,
                "500", UNEXPECTED_ERROR)),
            Arguments.of(PRODUCT, "patch", Map.of(
                "200", "Entity updated",
                "204", "Update applied, no content returned",
                "400", "Validation failed or malformed resource identifier",
                "403", ACCESS_DENIED,
                "404", DAL_OR_ENTITY_NOT_FOUND,
                "409", CONFLICT,
                "500", UNEXPECTED_ERROR)),
            Arguments.of(PRODUCT, "delete", Map.of(
                "204", "Entity deleted",
                "400", MALFORMED_ID,
                "403", ACCESS_DENIED,
                "404", DAL_OR_ENTITY_NOT_FOUND,
                "409", CONFLICT,
                "500", UNEXPECTED_ERROR))
        );
    }

    @ParameterizedTest(name = "{1} {0}")
    @MethodSource("operations")
    void apiDocs_declareEveryResponseOfTheOperation(String path, String method, Map<String, String> expected)
        throws Exception {
        JsonNode responses = apiDocs().get("paths").get(path).get(method).get("responses");

        assertThat(responses.propertyNames()).containsExactlyInAnyOrderElementsOf(expected.keySet());
        expected.forEach((status, description) -> {
            JsonNode response = responses.get(status);
            assertThat(response.get("description").asString()).as(status).isEqualTo(description);
            if (status.startsWith("4") || status.startsWith("5")) {
                assertThat(response.path("content").propertyNames()).as(status)
                    .containsExactly("application/problem+json");
                assertThat(response.path("content").path("application/problem+json").path("schema").path("$ref")
                    .asString()).as(status).endsWith("/ProblemDetail");
            } else if ("204".equals(status)) {
                assertThat(response.has("content")).as(status).isFalse();
            } else {
                assertThat(response.path("content").has("application/json")).as(status).isTrue();
            }
        });
    }

    private JsonNode apiDocs() throws Exception {
        String body = mockMvc.perform(get("/v3/api-docs"))
            .andExpect(status().isOk())
            .andReturn()
            .getResponse()
            .getContentAsString();
        return mapper.readTree(body);
    }

    private static List<String> parameterNames(JsonNode operation) {
        List<String> names = new ArrayList<>();
        operation.get("parameters").forEach(parameter -> names.add(parameter.get("name").asString()));
        return names;
    }
}
