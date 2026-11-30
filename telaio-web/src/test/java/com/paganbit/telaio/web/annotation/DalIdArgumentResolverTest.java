package com.paganbit.telaio.web.annotation;

import com.paganbit.telaio.core.Dal;
import com.paganbit.telaio.core.exception.DalNotFoundException;
import com.paganbit.telaio.core.registry.DalDefinitionEntry;
import com.paganbit.telaio.core.registry.DalManager;
import com.paganbit.telaio.introspection.DefaultSimpleTypePredicate;
import com.paganbit.telaio.rest.contract.DalIdCodecException;
import com.paganbit.telaio.web.DalRestApiV1;
import com.paganbit.telaio.web.channel.DalRestChannelDefinition;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.MethodParameter;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.servlet.HandlerMapping;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JavaType;
import tools.jackson.databind.ObjectMapper;

import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Unit tests for {@link DalIdArgumentResolver}: the decoding of simple and complex ids, and the rejection of
 * unknown, internal, and hidden DALs before the id is decoded.
 */
@ExtendWith(MockitoExtension.class)
class DalIdArgumentResolverTest {

    @Mock
    private DalManager dalManager;

    @Mock
    private ObjectMapper objectMapper;

    @Mock
    private NativeWebRequest webRequest;

    @Mock
    private WebDataBinderFactory binderFactory;

    @Mock
    private Dal<Object, Object> dalService;

    @Mock
    private JavaType javaType;

    private static final DalDefinitionEntry EXPOSED = new DalDefinitionEntry("testDal", StubDal.class);
    private static final DalDefinitionEntry INTERNAL = new DalDefinitionEntry("testDal", StubDal.class, true);
    private static final DalDefinitionEntry HIDDEN = new DalDefinitionEntry("testDal", HiddenDal.class);

    private DalIdArgumentResolver resolver;
    private Map<String, String> pathVariables;

    @BeforeEach
    void setUp() {
        resolver = new DalIdArgumentResolver(
            dalManager, new DalRestChannelDefinition(), objectMapper, new DefaultSimpleTypePredicate());
        pathVariables = new HashMap<>();
        pathVariables.put(DalRestApiV1.PATH_VARIABLE_DAL_NAME, "testDal");
        pathVariables.put(DalRestApiV1.PATH_VARIABLE_ID, "123");
    }

    @Test
    void supportsParameter_withDalId_isTrue() throws NoSuchMethodException {
        Method method = TestController.class.getMethod("methodWithDalId", Object.class);
        MethodParameter parameter = new MethodParameter(method, 0);

        assertTrue(resolver.supportsParameter(parameter));
    }

    @Test
    void supportsParameter_withoutDalId_isFalse() throws NoSuchMethodException {
        Method method = TestController.class.getMethod("methodWithoutDalId", Object.class);
        MethodParameter parameter = new MethodParameter(method, 0);

        assertFalse(resolver.supportsParameter(parameter));
    }

    @Test
    void resolveArgument_convertsASimpleId() throws Exception {
        Method method = TestController.class.getMethod("methodWithDalId", Object.class);
        MethodParameter parameter = new MethodParameter(method, 0);

        when(webRequest.getAttribute(
            HandlerMapping.URI_TEMPLATE_VARIABLES_ATTRIBUTE,
            RequestAttributes.SCOPE_REQUEST
        )).thenReturn(pathVariables);
        doReturn(EXPOSED).when(dalManager).getDefinitionByName(anyString());
        doReturn(dalService).when(dalManager).getServiceByName(anyString());
        doReturn(Long.class).when(dalService).getIdClass();
        doReturn(javaType).when(objectMapper).constructType(any(Class.class));
        doReturn(123L).when(objectMapper).convertValue(anyString(), any(JavaType.class));

        Object result = resolver.resolveArgument(parameter, null, webRequest, binderFactory);

        assertEquals(123L, result);
        verify(objectMapper).convertValue(eq("123"), any(JavaType.class));
    }

    @Test
    void resolveArgument_decodesAndDeserializesAComplexId() throws Exception {
        Method method = TestController.class.getMethod("methodWithDalId", Object.class);
        MethodParameter parameter = new MethodParameter(method, 0);

        ComplexId complexId = new ComplexId("test", 123);
        String json = "{\"name\":\"test\",\"value\":123}";
        String encodedId = Base64.getUrlEncoder().encodeToString(json.getBytes(StandardCharsets.UTF_8));
        pathVariables.put(DalRestApiV1.PATH_VARIABLE_ID, encodedId);

        when(webRequest.getAttribute(
            HandlerMapping.URI_TEMPLATE_VARIABLES_ATTRIBUTE,
            RequestAttributes.SCOPE_REQUEST
        )).thenReturn(pathVariables);
        doReturn(EXPOSED).when(dalManager).getDefinitionByName(anyString());
        doReturn(dalService).when(dalManager).getServiceByName(anyString());
        doReturn(ComplexId.class).when(dalService).getIdClass();
        doReturn(javaType).when(objectMapper).constructType(any(Class.class));
        doReturn(complexId).when(objectMapper).readValue(anyString(), any(JavaType.class));

        Object result = resolver.resolveArgument(parameter, null, webRequest, binderFactory);

        assertEquals(complexId, result);
        verify(objectMapper).readValue(eq(json), any(JavaType.class));
    }

    @Test
    void resolveArgument_withUnknownDal_throwsNotFoundWithoutTouchingTheBeanFactory() throws NoSuchMethodException {
        Method method = TestController.class.getMethod("methodWithDalId", Object.class);
        MethodParameter parameter = new MethodParameter(method, 0);

        when(webRequest.getAttribute(
            HandlerMapping.URI_TEMPLATE_VARIABLES_ATTRIBUTE,
            RequestAttributes.SCOPE_REQUEST
        )).thenReturn(pathVariables);
        doThrow(new DalNotFoundException("testDal")).when(dalManager).getDefinitionByName("testDal");

        assertThrows(DalNotFoundException.class, () ->
            resolver.resolveArgument(parameter, null, webRequest, binderFactory));
        verify(dalManager, never()).getServiceByName(anyString());
    }

    @Test
    void resolveArgument_withInternalDal_throwsTheSameNotFoundAsAnUnknownName() throws NoSuchMethodException {
        Method method = TestController.class.getMethod("methodWithDalId", Object.class);
        MethodParameter parameter = new MethodParameter(method, 0);

        when(webRequest.getAttribute(
            HandlerMapping.URI_TEMPLATE_VARIABLES_ATTRIBUTE,
            RequestAttributes.SCOPE_REQUEST
        )).thenReturn(pathVariables);
        doReturn(INTERNAL).when(dalManager).getDefinitionByName("testDal");

        DalNotFoundException ex = assertThrows(DalNotFoundException.class, () ->
            resolver.resolveArgument(parameter, null, webRequest, binderFactory));
        assertEquals("DAL service not found: testDal", ex.getMessage());
        verify(dalManager, never()).getServiceByName(anyString());
    }

    @Test
    void resolveArgument_withDalHiddenFromRest_throwsNotFoundBeforeDecodingTheId() throws NoSuchMethodException {
        Method method = TestController.class.getMethod("methodWithDalId", Object.class);
        MethodParameter parameter = new MethodParameter(method, 0);

        // A malformed id must not turn into a 400 that reveals the DAL exists.
        pathVariables.put(DalRestApiV1.PATH_VARIABLE_ID, "not-an-id");
        when(webRequest.getAttribute(
            HandlerMapping.URI_TEMPLATE_VARIABLES_ATTRIBUTE,
            RequestAttributes.SCOPE_REQUEST
        )).thenReturn(pathVariables);
        doReturn(HIDDEN).when(dalManager).getDefinitionByName("testDal");

        DalNotFoundException ex = assertThrows(DalNotFoundException.class, () ->
            resolver.resolveArgument(parameter, null, webRequest, binderFactory));
        assertEquals("DAL service not found: testDal", ex.getMessage());
        verify(dalManager, never()).getServiceByName(anyString());
        verifyNoInteractions(objectMapper);
    }

    @Test
    void resolveArgument_withoutPathVariables_throwsIllegalStateException() throws NoSuchMethodException {
        Method method = TestController.class.getMethod("methodWithDalId", Object.class);
        MethodParameter parameter = new MethodParameter(method, 0);

        when(webRequest.getAttribute(
            HandlerMapping.URI_TEMPLATE_VARIABLES_ATTRIBUTE,
            RequestAttributes.SCOPE_REQUEST
        )).thenReturn(null);

        assertThrows(IllegalStateException.class, () ->
            resolver.resolveArgument(parameter, null, webRequest, binderFactory));
    }

    @Test
    void resolveArgument_withoutIdOrDalName_throwsIllegalStateException() throws NoSuchMethodException {
        Method method = TestController.class.getMethod("methodWithDalId", Object.class);
        MethodParameter parameter = new MethodParameter(method, 0);

        pathVariables.remove(DalRestApiV1.PATH_VARIABLE_ID);
        when(webRequest.getAttribute(
            HandlerMapping.URI_TEMPLATE_VARIABLES_ATTRIBUTE,
            RequestAttributes.SCOPE_REQUEST
        )).thenReturn(pathVariables);

        assertThrows(IllegalStateException.class, () ->
            resolver.resolveArgument(parameter, null, webRequest, binderFactory));

        pathVariables.put(DalRestApiV1.PATH_VARIABLE_ID, "123");
        pathVariables.remove(DalRestApiV1.PATH_VARIABLE_DAL_NAME);
        when(webRequest.getAttribute(
            HandlerMapping.URI_TEMPLATE_VARIABLES_ATTRIBUTE,
            RequestAttributes.SCOPE_REQUEST
        )).thenReturn(pathVariables);

        assertThrows(IllegalStateException.class, () ->
            resolver.resolveArgument(parameter, null, webRequest, binderFactory));
    }

    @Test
    void resolveArgument_withInvalidBase64_throwsDalIdCodecException() throws NoSuchMethodException {
        Method method = TestController.class.getMethod("methodWithDalId", Object.class);
        MethodParameter parameter = new MethodParameter(method, 0);

        pathVariables.put(DalRestApiV1.PATH_VARIABLE_ID, "!@#$%^&*()");
        when(webRequest.getAttribute(
            HandlerMapping.URI_TEMPLATE_VARIABLES_ATTRIBUTE,
            RequestAttributes.SCOPE_REQUEST
        )).thenReturn(pathVariables);
        doReturn(EXPOSED).when(dalManager).getDefinitionByName(anyString());
        doReturn(dalService).when(dalManager).getServiceByName(anyString());
        doReturn(ComplexId.class).when(dalService).getIdClass();

        // Propagates as-is; TelaioWebExceptionHandler maps it to a generic 400.
        assertThrows(DalIdCodecException.class, () ->
            resolver.resolveArgument(parameter, null, webRequest, binderFactory));
    }

    @Test
    void resolveArgument_withMalformedJson_throwsDalIdCodecException() throws Exception {
        Method method = TestController.class.getMethod("methodWithDalId", Object.class);
        MethodParameter parameter = new MethodParameter(method, 0);

        String json = "{\"name\":\"test\",\"value\":123}";
        String encodedId = Base64.getUrlEncoder().encodeToString(json.getBytes(StandardCharsets.UTF_8));
        pathVariables.put(DalRestApiV1.PATH_VARIABLE_ID, encodedId);

        when(webRequest.getAttribute(
            HandlerMapping.URI_TEMPLATE_VARIABLES_ATTRIBUTE,
            RequestAttributes.SCOPE_REQUEST
        )).thenReturn(pathVariables);
        doReturn(EXPOSED).when(dalManager).getDefinitionByName(anyString());
        doReturn(dalService).when(dalManager).getServiceByName(anyString());
        doReturn(ComplexId.class).when(dalService).getIdClass();
        doReturn(javaType).when(objectMapper).constructType(any(Class.class));
        doThrow(new JacksonException("Test error") {
        }).when(objectMapper).readValue(anyString(), any(JavaType.class));

        // The shared DalIdCodec wraps deserialization failures; the resolver lets them propagate
        // so TelaioWebExceptionHandler maps them to a generic 400.
        assertThrows(DalIdCodecException.class, () ->
            resolver.resolveArgument(parameter, null, webRequest, binderFactory));
    }

    @Test
    void resolveArgument_usesTheCustomPathVariableName() throws Exception {
        Method method = TestController.class.getMethod("methodWithCustomDalId", Object.class);
        MethodParameter parameter = new MethodParameter(method, 0);

        pathVariables.put("customId", "456");
        when(webRequest.getAttribute(
            HandlerMapping.URI_TEMPLATE_VARIABLES_ATTRIBUTE,
            RequestAttributes.SCOPE_REQUEST
        )).thenReturn(pathVariables);
        doReturn(EXPOSED).when(dalManager).getDefinitionByName(anyString());
        doReturn(dalService).when(dalManager).getServiceByName(anyString());
        doReturn(Long.class).when(dalService).getIdClass();
        doReturn(javaType).when(objectMapper).constructType(any(Class.class));
        doReturn(456L).when(objectMapper).convertValue(eq("456"), any(JavaType.class));

        Object result = resolver.resolveArgument(parameter, null, webRequest, binderFactory);

        assertEquals(456L, result);
        verify(objectMapper).convertValue(eq("456"), any(JavaType.class));
    }

    @SuppressWarnings("unused")
    static class TestController {
        public void methodWithDalId(@DalId Object id) {
            //noop
        }

        public void methodWithCustomDalId(@DalId("customId") Object id) {
            //noop
        }

        public void methodWithoutDalId(Object id) {
            //noop
        }
    }

    record ComplexId(String name, int value) {
    }

    abstract static class StubDal implements Dal<Object, Object> {
    }

    @DalWeb(operations = {})
    abstract static class HiddenDal implements Dal<Object, Object> {
    }
}
