package com.paganbit.telaio.web.annotation;

import com.paganbit.telaio.core.Dal;
import com.paganbit.telaio.core.exception.DalNotFoundException;
import com.paganbit.telaio.core.registry.DalCatalog;
import com.paganbit.telaio.core.registry.DalDefinitionEntry;
import com.paganbit.telaio.rest.contract.DalIdCodec;
import com.paganbit.telaio.web.DalRestApiV1;
import com.paganbit.telaio.web.channel.DalRestChannelDefinition;
import org.apache.commons.lang3.StringUtils;
import org.jspecify.annotations.NonNull;
import org.springframework.core.MethodParameter;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;
import org.springframework.web.servlet.HandlerMapping;
import tools.jackson.databind.ObjectMapper;

import java.util.Map;
import java.util.Objects;
import java.util.function.Predicate;

/**
 * Resolves a {@link DalId} parameter by decoding the path variable to the id type of the DAL named in the
 * path.
 *
 * <p>The DAL is resolved through its definition. An unknown name, an internal DAL, and a DAL exposing
 * nothing on REST raise {@link DalNotFoundException} before the id is decoded.</p>
 *
 * @author Marco Pagan
 * @see DalId
 * @see com.paganbit.telaio.core.Dal#getIdClass()
 * @since 1.0.0
 */
public class DalIdArgumentResolver implements HandlerMethodArgumentResolver {

    private final DalCatalog catalog;
    private final DalRestChannelDefinition restChannel;
    private final DalIdCodec dalIdCodec;

    /**
     * Creates the resolver.
     *
     * @param catalog             the catalog of the DALs
     * @param restChannel         the definition of the REST channel
     * @param objectMapper        the mapper of the id codec
     * @param simpleTypePredicate the predicate telling which identifier types travel as their string form
     */
    public DalIdArgumentResolver(
        DalCatalog catalog,
        DalRestChannelDefinition restChannel,
        ObjectMapper objectMapper,
        Predicate<Class<?>> simpleTypePredicate
    ) {
        this.catalog = catalog;
        this.restChannel = restChannel;
        this.dalIdCodec = new DalIdCodec(objectMapper, simpleTypePredicate);
    }

    @Override
    public boolean supportsParameter(MethodParameter parameter) {
        return parameter.hasParameterAnnotation(DalId.class);
    }

    @Override
    @SuppressWarnings("unchecked")
    public Object resolveArgument(
        @NonNull MethodParameter parameter,
        ModelAndViewContainer mavContainer,
        NativeWebRequest webRequest,
        WebDataBinderFactory binderFactory
    ) {
        final var pathVariables = (Map<String, String>) webRequest.getAttribute(
            HandlerMapping.URI_TEMPLATE_VARIABLES_ATTRIBUTE,
            RequestAttributes.SCOPE_REQUEST
        );
        if (pathVariables == null) {
            throw new IllegalStateException("Missing URI template variables.");
        }

        DalId dalId = parameter.getParameterAnnotation(DalId.class);
        String idVariableName = Objects.requireNonNull(dalId).value();
        String rawId = pathVariables.get(idVariableName);
        String dalName = pathVariables.get(DalRestApiV1.PATH_VARIABLE_DAL_NAME);

        if (StringUtils.isBlank(rawId) || StringUtils.isBlank(dalName)) {
            throw new IllegalStateException("Missing '%s' or '%s' in URI path."
                .formatted(idVariableName, DalRestApiV1.PATH_VARIABLE_DAL_NAME));
        }

        Dal<?, ?> dal = exposedDal(dalName);
        return dalIdCodec.decode(rawId, dal.getIdClass());
    }

    /**
     * Returns the DAL of a name, or raises {@link DalNotFoundException} when it is unknown, internal, or
     * exposes nothing on REST.
     */
    private Dal<?, ?> exposedDal(String dalName) {
        DalDefinitionEntry definition = catalog.getDefinitionByName(dalName);
        if (definition.internal() || restChannel.exposedOperations(definition.dalClass()).isEmpty()) {
            throw new DalNotFoundException(dalName);
        }
        return catalog.getServiceByName(definition.name());
    }
}
