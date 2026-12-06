package com.paganbit.telaio.web.annotation;

import jakarta.servlet.http.HttpServletRequest;
import org.jspecify.annotations.NonNull;
import org.springframework.core.MethodParameter;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.http.server.ServletServerHttpRequest;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;
import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.ObjectReader;

import java.io.IOException;
import java.util.Map;
import java.util.Objects;

/**
 * Resolves the {@link DalPayload} parameters: reads the JSON object of the request body into a map, with
 * every number written with a decimal point or an exponent as a {@link java.math.BigDecimal}.
 *
 * <p>A missing, {@code null}, or malformed body raises an {@link HttpMessageNotReadableException}.</p>
 *
 * @author Marco Pagan
 * @since 3.0.0
 */
public class DalPayloadArgumentResolver implements HandlerMethodArgumentResolver {

    private static final TypeReference<Map<String, Object>> MAP_TYPE = new TypeReference<>() {
    };

    private final ObjectReader reader;

    /**
     * Creates the resolver.
     *
     * @param objectMapper the mapper the body is read with
     */
    public DalPayloadArgumentResolver(ObjectMapper objectMapper) {
        this.reader = objectMapper.readerFor(MAP_TYPE).with(DeserializationFeature.USE_BIG_DECIMAL_FOR_FLOATS);
    }

    @Override
    public boolean supportsParameter(MethodParameter parameter) {
        return parameter.hasParameterAnnotation(DalPayload.class)
            && Map.class.isAssignableFrom(parameter.getParameterType());
    }

    @Override
    public Object resolveArgument(
        @NonNull MethodParameter parameter,
        ModelAndViewContainer mavContainer,
        @NonNull NativeWebRequest webRequest,
        WebDataBinderFactory binderFactory
    ) {
        HttpServletRequest request = Objects.requireNonNull(webRequest.getNativeRequest(HttpServletRequest.class));
        ServletServerHttpRequest inputMessage = new ServletServerHttpRequest(request);
        Map<String, Object> body;
        try {
            body = reader.readValue(inputMessage.getBody());
        } catch (JacksonException | IOException e) {
            throw new HttpMessageNotReadableException("JSON parse error: " + e.getMessage(), e, inputMessage);
        }
        if (body == null) {
            throw new HttpMessageNotReadableException("Required request body is missing", inputMessage);
        }
        return body;
    }
}
