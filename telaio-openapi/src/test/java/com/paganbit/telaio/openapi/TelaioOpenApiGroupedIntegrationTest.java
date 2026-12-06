package com.paganbit.telaio.openapi;

import com.paganbit.telaio.core.version.TelaioVersionProvider;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Integration tests of the grouped mode: the {@code TELAIO} group document contains the operations of each
 * DAL and carries the Telaio information.
 */
@SpringBootTest(
    webEnvironment = SpringBootTest.WebEnvironment.MOCK,
    classes = OpenApiTestApplication.class,
    properties = "telaio.web.openapi.enabled=true"
)
@AutoConfigureMockMvc
class TelaioOpenApiGroupedIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper mapper;

    @Autowired
    private TelaioVersionProvider versionProvider;

    @Test
    void telaioGroupDocument_containsTheOperationsOfEachDal() throws Exception {
        JsonNode doc = telaioGroupDocument();
        JsonNode paths = doc.get("paths");

        assertThat(paths.has("/dal/v1/products")).isTrue();
        assertThat(paths.has("/dal/v1/products/{id}")).isTrue();
        assertThat(paths.has("/dal/v1/notes")).isTrue();
        assertThat(paths.has("/dal/v1/{dalName}")).isFalse();

        // The orphan controller @Tag must not survive in the TELAIO group (Swagger UI primaryName=TELAIO).
        assertThat(doc.path("tags").toString()).doesNotContain("DAL API v1");
    }

    @Test
    void telaioGroupDocument_carriesTheTelaioInfo() throws Exception {
        JsonNode info = telaioGroupDocument().get("info");

        assertThat(info.get("title").asString()).isEqualTo("Telaio API");
        assertThat(info.get("version").asString()).isEqualTo(versionProvider.getVersion());
        assertThat(info.get("contact").get("name").asString()).isEqualTo("Marco Pagan");
        assertThat(info.get("contact").get("email").asString()).isEqualTo("marcopag90@gmail.com");
        assertThat(info.get("contact").get("url").asString()).isEqualTo("https://github.com/marcopag90/telaio");
        assertThat(info.get("license").get("name").asString()).isEqualTo("Apache 2.0");
        assertThat(info.get("license").get("url").asString())
            .isEqualTo("https://www.apache.org/licenses/LICENSE-2.0.html");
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
