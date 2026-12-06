package com.paganbit.telaio.web.annotation;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.core.MethodParameter;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.ServletWebRequest;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link DalPayloadArgumentResolver}: the supported parameters, the decimal numbers read as
 * {@link BigDecimal} at every level, and the rejection of a missing, {@code null}, or malformed body.
 */
class DalPayloadArgumentResolverTest {

    private final DalPayloadArgumentResolver resolver = new DalPayloadArgumentResolver(new JsonMapper());

    @SuppressWarnings("unused")
    void handler(@DalPayload Map<String, Object> payload, Map<String, Object> plain, @DalPayload String text) {
        // signature only
    }

    @Test
    void supportsParameter_acceptsOnlyAnnotatedMaps() throws Exception {
        assertThat(resolver.supportsParameter(parameter(0))).isTrue();
        assertThat(resolver.supportsParameter(parameter(1))).isFalse();
        assertThat(resolver.supportsParameter(parameter(2))).isFalse();
    }

    @Test
    @SuppressWarnings("unchecked")
    void resolveArgument_readsDecimalsAsBigDecimalAtEveryLevel() throws Exception {
        String body = """
            {"price": 12345678901234567.89, "stock": 3, "nested": {"rate": 0.1}, "list": [1.50, 2], "big": 1e3}
            """;

        Object resolved = resolver.resolveArgument(parameter(0), null, request(body), null);

        assertThat(resolved).isInstanceOf(Map.class);
        assertThat((Map<String, Object>) resolved)
            .containsEntry("price", new BigDecimal("12345678901234567.89"))
            .containsEntry("stock", 3)
            .containsEntry("nested", Map.of("rate", new BigDecimal("0.1")))
            .containsEntry("list", List.of(new BigDecimal("1.50"), 2))
            .containsEntry("big", new BigDecimal("1e3"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"{\"name\": ", "", "null"})
    void resolveArgument_withMalformedEmptyOrNullBody_throwsNotReadable(String body) throws Exception {
        MethodParameter parameter = parameter(0);
        ServletWebRequest request = request(body);

        assertThatThrownBy(() -> resolver.resolveArgument(parameter, null, request, null))
            .isInstanceOf(HttpMessageNotReadableException.class);
    }

    private static MethodParameter parameter(int index) throws NoSuchMethodException {
        var method = DalPayloadArgumentResolverTest.class.getDeclaredMethod("handler", Map.class, Map.class,
            String.class);
        return new MethodParameter(method, index);
    }

    private static ServletWebRequest request(String body) {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/dal/v1/products");
        request.setContentType("application/json");
        request.setContent(body.getBytes(StandardCharsets.UTF_8));
        return new ServletWebRequest(request);
    }
}
