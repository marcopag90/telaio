package com.paganbit.telaio.openapi;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Integration tests of the document with a single {@code DAL} tag and the example filters on.
 */
@SpringBootTest(
    webEnvironment = SpringBootTest.WebEnvironment.MOCK,
    classes = OpenApiTestApplication.class,
    properties = {"telaio.openapi.tag-per-dal=false", "telaio.openapi.include-examples=true"}
)
@AutoConfigureMockMvc
class TelaioOpenApiOptionsIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper mapper;

    @Test
    void apiDocs_withTagPerDalOff_shareTheDalTag() throws Exception {
        JsonNode paths = apiDocs().get("paths");
        Set<String> tags = new HashSet<>();
        paths.propertyNames().forEach(path -> paths.get(path).forEach(
            operation -> operation.get("tags").forEach(tag -> tags.add(tag.asString()))));

        assertThat(paths.has("/dal/v1/products")).isTrue();
        assertThat(tags).containsExactly("DAL");
    }

    @Test
    void apiDocs_withExamplesOn_attachAnExampleFilterToQ() throws Exception {
        JsonNode parameters = apiDocs().get("paths").get("/dal/v1/products").get("get").get("parameters");
        List<String> examples = new ArrayList<>();
        parameters.forEach(parameter -> {
            if ("q".equals(parameter.get("name").asString())) {
                examples.add(parameter.path("example").asString());
            }
        });

        assertThat(examples).containsExactly("name ~ '*text*'");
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
