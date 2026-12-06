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

import java.util.List;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Integration tests of the grouped mode with the per-DAL generation off: the {@code TELAIO} group document
 * holds the templated operations, with their request bodies and responses.
 */
@SpringBootTest(
    webEnvironment = SpringBootTest.WebEnvironment.MOCK,
    classes = OpenApiTestApplication.class,
    properties = {"telaio.web.openapi.enabled=true", "telaio.openapi.enabled=false"}
)
@AutoConfigureMockMvc
class TelaioOpenApiGroupedTemplatedIntegrationTest {

    private static final String COLLECTION = "/dal/v1/{dalName}";
    private static final String ITEM = "/dal/v1/{dalName}/{id}";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper mapper;

    static Stream<Arguments> operations() {
        return Stream.of(
            Arguments.of(COLLECTION, "post", List.of("201", "400", "403", "404")),
            Arguments.of(COLLECTION, "get", List.of("200", "400", "403", "404")),
            Arguments.of(ITEM, "get", List.of("200", "400", "403", "404")),
            Arguments.of(ITEM, "patch", List.of("200", "204", "400", "403", "404", "409")),
            Arguments.of(ITEM, "delete", List.of("204", "400", "403", "404", "409"))
        );
    }

    @ParameterizedTest(name = "{1} {0}")
    @MethodSource("operations")
    void telaioGroupDocument_declaresTheResponsesOfTheTemplatedOperation(
        String path, String method, List<String> expected) throws Exception {
        JsonNode responses = telaioGroupDocument().get("paths").get(path).get(method).get("responses");

        assertThat(responses.propertyNames()).containsExactlyInAnyOrderElementsOf(expected);
    }

    @Test
    void telaioGroupDocument_holdsOnlyTheTemplatedPaths() throws Exception {
        JsonNode paths = telaioGroupDocument().get("paths");

        assertThat(paths.propertyNames()).containsExactlyInAnyOrder(COLLECTION, ITEM);
    }

    @Test
    void telaioGroupDocument_documentsTheBodyOfCreateAndUpdate() throws Exception {
        JsonNode paths = telaioGroupDocument().get("paths");

        for (JsonNode operation : List.of(paths.get(COLLECTION).get("post"), paths.get(ITEM).get("patch"))) {
            assertThat(operation.get("requestBody").get("required").asBoolean()).isTrue();
            assertThat(operation.get("requestBody").get("content").has("application/json")).isTrue();
        }
    }

    private JsonNode telaioGroupDocument() throws Exception {
        String body = mockMvc.perform(get("/v3/api-docs/TELAIO"))
            .andExpect(status().isOk())
            .andReturn()
            .getResponse()
            .getContentAsString();
        return mapper.readTree(body);
    }
}
