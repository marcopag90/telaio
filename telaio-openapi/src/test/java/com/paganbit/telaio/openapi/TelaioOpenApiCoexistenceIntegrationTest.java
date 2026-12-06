package com.paganbit.telaio.openapi;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Integration tests of the default document of an application with its own controller: the endpoints of the
 * application and the operations of each DAL side by side.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK, classes = OpenApiTestApplication.class)
@AutoConfigureMockMvc
@Import(TelaioOpenApiCoexistenceIntegrationTest.HostController.class)
class TelaioOpenApiCoexistenceIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper mapper;

    @Test
    void apiDocs_holdTheHostEndpointsAndTheDalOperations() throws Exception {
        JsonNode paths = apiDocs().get("paths");

        assertThat(paths.path("/host/ping").has("get")).isTrue();
        assertThat(paths.has("/dal/v1/products")).isTrue();
        assertThat(paths.has("/dal/v1/products/{id}")).isTrue();
    }

    @Test
    void telaioGroupDocument_withoutGroupEnabled_isNotFound() throws Exception {
        mockMvc.perform(get("/v3/api-docs/TELAIO")).andExpect(status().isNotFound());
    }

    private JsonNode apiDocs() throws Exception {
        String body = mockMvc.perform(get("/v3/api-docs"))
            .andExpect(status().isOk())
            .andReturn()
            .getResponse()
            .getContentAsString();
        return mapper.readTree(body);
    }

    /**
     * A controller of the application, unrelated to the DAL API.
     */
    @RestController
    static class HostController {

        @GetMapping("/host/ping")
        String ping() {
            return "pong";
        }
    }
}
