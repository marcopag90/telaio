package com.paganbit.telaio.showcase.it;

import com.paganbit.telaio.showcase.TestcontainersConfiguration;
import org.jspecify.annotations.Nullable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.TestRestTemplate;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.http.*;
import org.springframework.test.context.ActiveProfiles;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Base of the showcase integration tests: the whole application on a random port, against real databases,
 * called over HTTP through the security filter chain.
 *
 * <p>Every subclass keeps the same annotations, so one application context serves the whole suite. The
 * helpers authenticate as {@value #DEVELOPER}, {@value #ADMIN}, or {@value #USER}, whose password is their
 * name, or anonymously with {@code null}.</p>
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@AutoConfigureTestRestTemplate
@Import({TestcontainersConfiguration.class, AuditCaptureTestConfig.class})
abstract class AbstractShowcaseIT {

    protected static final String DEVELOPER = "developer";
    protected static final String ADMIN = "admin";
    protected static final String USER = "user";

    /**
     * Jackson 3 mapper for building request bodies and reading response trees.
     */
    protected static final JsonMapper JSON = JsonMapper.builder().build();

    @LocalServerPort
    protected int port;

    @Autowired
    protected TestRestTemplate rest;

    // --- URL building -------------------------------------------------------------------------

    protected String url(String dalName) {
        return "http://localhost:" + port + "/dal/v1/" + dalName;
    }

    protected String url(String dalName, Object id) {
        return url(dalName) + "/" + id;
    }

    // --- REST verbs (each returns the raw response so tests assert status and body) -----------

    protected ResponseEntity<String> create(@Nullable String user, String dalName, String jsonBody) {
        return exchange(user, HttpMethod.POST, url(dalName), jsonBody);
    }

    protected ResponseEntity<String> list(@Nullable String user, String dalName, @Nullable String query) {
        String target = query == null ? url(dalName) : url(dalName) + "?" + query;
        return exchange(user, HttpMethod.GET, target, null);
    }

    protected ResponseEntity<String> getOne(@Nullable String user, String dalName, Object id) {
        return exchange(user, HttpMethod.GET, url(dalName, id), null);
    }

    protected ResponseEntity<String> patch(@Nullable String user, String dalName, Object id, String jsonBody) {
        return exchange(user, HttpMethod.PATCH, url(dalName, id), jsonBody);
    }

    protected ResponseEntity<String> delete(@Nullable String user, String dalName, Object id) {
        return exchange(user, HttpMethod.DELETE, url(dalName, id), null);
    }

    protected ResponseEntity<String> exchange(
        @Nullable String user,
        HttpMethod method,
        String url,
        @Nullable String body
    ) {
        HttpHeaders headers = new HttpHeaders();
        if (user != null) {
            // The showcase seeds each user with username == password.
            headers.setBasicAuth(user, user);
        }
        headers.setAccept(List.of(MediaType.APPLICATION_JSON));
        if (body != null) {
            headers.setContentType(MediaType.APPLICATION_JSON);
        }
        HttpEntity<String> httpEntity = new HttpEntity<>(body, headers);
        return rest.exchange(url, method, httpEntity, String.class);
    }

    // --- JSON helpers -------------------------------------------------------------------------

    /**
     * Parses a response body into a Jackson tree.
     */
    protected JsonNode tree(ResponseEntity<String> response) {
        return JSON.readTree(response.getBody());
    }

    /**
     * Serializes a map to a JSON request body. Use a raw JSON string when null values are needed.
     */
    protected String body(Map<String, ?> map) {
        return JSON.writeValueAsString(map);
    }

    // --- Assertions ---------------------------------------------------------------------------

    /**
     * Asserts the generic client fault for a well-formed {@code q=} filter the request cannot honor
     * (unknown, non-persistent, or non-readable field, or unknown function), the same body in every case.
     */
    protected void assertInvalidFilter(ResponseEntity<String> response) {
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(tree(response).path("detail").asString()).isEqualTo("Invalid filter expression");
    }

    /**
     * Asserts the generic client fault for a {@code sort=} property the request cannot honor
     * (unknown, non-persistent, or non-readable), the same body in every case.
     */
    protected void assertInvalidSort(ResponseEntity<String> response) {
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(tree(response).path("detail").asString()).isEqualTo("Invalid sort parameter");
    }
}
