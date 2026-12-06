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
 * Integration tests of the document springdoc derives from the annotations of {@code DalRestApiV1}, with the
 * per-DAL generation off: the templated operations, their request bodies, and every declared response.
 */
@SpringBootTest(
    webEnvironment = SpringBootTest.WebEnvironment.MOCK,
    classes = OpenApiTestApplication.class,
    properties = "telaio.openapi.enabled=false"
)
@AutoConfigureMockMvc
class TelaioOpenApiTemplatedIntegrationTest {

    private static final String COLLECTION = "/dal/v1/{dalName}";
    private static final String ITEM = "/dal/v1/{dalName}/{id}";
    private static final String ACCESS_DENIED = "Access denied";
    private static final String CONFLICT = "Concurrent modification of a versioned entity: re-read and retry";
    private static final String MALFORMED_ID = "Malformed resource identifier";
    private static final String DAL_NOT_FOUND = "DAL service not found";
    private static final String DAL_OR_ENTITY_NOT_FOUND = "DAL service or entity not found";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper mapper;

    static Stream<Arguments> operations() {
        return Stream.of(
            Arguments.of(COLLECTION, "post", Map.of(
                "201", "Entity created",
                "400", "Validation failed",
                "403", ACCESS_DENIED,
                "404", DAL_NOT_FOUND)),
            Arguments.of(COLLECTION, "get", Map.of(
                "200", "Page of entities",
                "400", "Malformed or inapplicable filter or sort",
                "403", ACCESS_DENIED,
                "404", DAL_NOT_FOUND)),
            Arguments.of(ITEM, "get", Map.of(
                "200", "Entity found",
                "400", MALFORMED_ID,
                "403", ACCESS_DENIED,
                "404", DAL_OR_ENTITY_NOT_FOUND)),
            Arguments.of(ITEM, "patch", Map.of(
                "200", "Entity updated",
                "204", "Update applied, no content returned",
                "400", "Validation failed or malformed resource identifier",
                "403", ACCESS_DENIED,
                "404", DAL_OR_ENTITY_NOT_FOUND,
                "409", CONFLICT)),
            Arguments.of(ITEM, "delete", Map.of(
                "204", "Entity deleted",
                "400", MALFORMED_ID,
                "403", ACCESS_DENIED,
                "404", DAL_OR_ENTITY_NOT_FOUND,
                "409", CONFLICT))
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
            if (status.startsWith("4")) {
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

    @Test
    void apiDocs_documentTheBodyOfCreateAndUpdate() throws Exception {
        JsonNode paths = apiDocs().get("paths");
        JsonNode create = paths.get(COLLECTION).get("post");
        JsonNode update = paths.get(ITEM).get("patch");

        for (JsonNode operation : List.of(create, update)) {
            assertThat(operation.get("requestBody").get("required").asBoolean()).isTrue();
            assertThat(operation.get("requestBody").get("content").has("application/json")).isTrue();
        }
        // Only the path variables are parameters: the body is not mistaken for a query parameter.
        assertThat(parameterNames(create)).containsExactly("dalName");
        assertThat(parameterNames(update)).containsExactly("dalName", "id");
    }

    private static List<String> parameterNames(JsonNode operation) {
        List<String> names = new ArrayList<>();
        operation.path("parameters").forEach(parameter -> names.add(parameter.get("name").asString()));
        return names;
    }

    private JsonNode apiDocs() throws Exception {
        String body = mockMvc.perform(get("/v3/api-docs"))
            .andExpect(status().isOk())
            .andReturn()
            .getResponse()
            .getContentAsString();
        return mapper.readTree(body);
    }
}
