package com.paganbit.telaio.web.autoconfigure;

import com.paganbit.telaio.core.autoconfigure.TelaioCoreAutoConfiguration;
import com.paganbit.telaio.core.registry.DalManager;
import com.paganbit.telaio.core.version.TelaioVersionProvider;
import com.paganbit.telaio.introspection.DefaultSimpleTypePredicate;
import com.paganbit.telaio.web.DalRestApiV1;
import com.paganbit.telaio.web.DalRestApiV1Controller;
import com.paganbit.telaio.web.TelaioOpenApiGroupCustomizer;
import com.paganbit.telaio.web.annotation.DalIdArgumentResolver;
import com.paganbit.telaio.web.annotation.DalPayloadArgumentResolver;
import com.paganbit.telaio.web.channel.DalRestChannelDefinition;
import com.paganbit.telaio.web.exception.TelaioAccessDeniedExceptionHandler;
import com.paganbit.telaio.web.exception.TelaioWebExceptionHandler;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import org.springdoc.core.models.GroupedOpenApi;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import tools.jackson.databind.ObjectMapper;

import java.util.List;

/**
 * {@link EnableAutoConfiguration Autoconfiguration} of telaio-web.
 *
 * <p>Active in a servlet web application. The {@code TELAIO} OpenAPI group is registered when springdoc
 * is on the classpath and {@code telaio.web.openapi.enabled} is {@code true}.</p>
 *
 * @author Marco Pagan
 * @since 1.0.0
 */
@AutoConfiguration(
    after = TelaioCoreAutoConfiguration.class,
    afterName = "com.paganbit.telaio.security.autoconfigure.TelaioSecurityAutoConfiguration"
)
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
@Import({DalRestApiV1Controller.class, TelaioWebExceptionHandler.class})
@EnableConfigurationProperties(TelaioWebProperties.class)
public class TelaioWebAutoConfiguration {

    /**
     * The definition of the REST channel.
     */
    @Bean
    @ConditionalOnMissingBean(DalRestChannelDefinition.class)
    DalRestChannelDefinition dalRestChannelDefinition() {
        return new DalRestChannelDefinition();
    }

    @Bean
    DalIdArgumentResolver dalIdArgumentResolver(
        DalManager dalManager,
        DalRestChannelDefinition restChannel,
        ObjectMapper objectMapper,
        ObjectProvider<DefaultSimpleTypePredicate> simpleTypePredicate
    ) {
        final var providedTypePredicate = simpleTypePredicate.getIfAvailable(DefaultSimpleTypePredicate::new);
        return new DalIdArgumentResolver(dalManager, restChannel, objectMapper, providedTypePredicate);
    }

    @Bean
    DalPayloadArgumentResolver dalPayloadArgumentResolver(ObjectMapper objectMapper) {
        return new DalPayloadArgumentResolver(objectMapper);
    }

    /**
     * The access-denied advice, registered when Spring Security is on the classpath.
     */
    // A separate bean, so that TelaioWebExceptionHandler never references a Spring Security type
    @Bean
    @ConditionalOnClass(name = "org.springframework.security.access.AccessDeniedException")
    TelaioAccessDeniedExceptionHandler telaioAccessDeniedExceptionHandler() {
        return new TelaioAccessDeniedExceptionHandler();
    }

    /**
     * Registers the {@link DalIdArgumentResolver} and the {@link DalPayloadArgumentResolver}.
     */
    @Configuration(proxyBeanMethods = false)
    static class TelaioWebMvcConfiguration implements WebMvcConfigurer {

        private final DalIdArgumentResolver dalIdArgumentResolver;
        private final DalPayloadArgumentResolver dalPayloadArgumentResolver;

        /**
         * Creates the configuration.
         *
         * @param dalIdArgumentResolver      the resolver of the {@code DalId} parameters
         * @param dalPayloadArgumentResolver the resolver of the {@code DalPayload} parameters
         */
        public TelaioWebMvcConfiguration(
            DalIdArgumentResolver dalIdArgumentResolver,
            DalPayloadArgumentResolver dalPayloadArgumentResolver
        ) {
            this.dalIdArgumentResolver = dalIdArgumentResolver;
            this.dalPayloadArgumentResolver = dalPayloadArgumentResolver;
        }

        @Override
        public void addArgumentResolvers(List<HandlerMethodArgumentResolver> resolvers) {
            resolvers.add(dalIdArgumentResolver);
            resolvers.add(dalPayloadArgumentResolver);
        }
    }

    /**
     * The {@code TELAIO} {@link GroupedOpenApi} group, registered when {@code telaio.web.openapi.enabled}
     * is {@code true}.
     */
    // Opt-in because declaring any GroupedOpenApi switches springdoc into grouped mode, hiding the
    // application's own endpoints until it declares its own groups.
    @Configuration(proxyBeanMethods = false)
    @ConditionalOnClass(GroupedOpenApi.class)
    @ConditionalOnProperty(prefix = "telaio.web.openapi", name = "enabled", havingValue = "true")
    static class OpenApiConfiguration {

        /**
         * The name of the group bean.
         */
        public static final String DAL_API_V1_GROUP_BEAN_NAME = "dalApiV1Group";

        private static final String GROUP_NAME = "TELAIO";
        private static final String INFO_TITLE = "Telaio API";
        private static final String CONTACT_NAME = "Marco Pagan";
        private static final String CONTACT_EMAIL = "marcopag90@gmail.com";
        private static final String CONTACT_URL = "https://github.com/marcopag90/telaio";
        private static final String LICENSE_NAME = "Apache 2.0";
        private static final String LICENSE_URL = "https://www.apache.org/licenses/LICENSE-2.0.html";

        private final TelaioVersionProvider versionProvider;

        OpenApiConfiguration(TelaioVersionProvider versionProvider) {
            this.versionProvider = versionProvider;
        }

        /**
         * Builds the group, with the Telaio {@link Info} and every {@link TelaioOpenApiGroupCustomizer}
         * bean as a group-scoped customizer. The version is the one of the Telaio library.
         */
        @Bean(DAL_API_V1_GROUP_BEAN_NAME)
        GroupedOpenApi dalApiV1Group(ObjectProvider<TelaioOpenApiGroupCustomizer> groupCustomizers) {
            GroupedOpenApi.Builder builder = GroupedOpenApi.builder()
                .group(GROUP_NAME)
                .pathsToMatch(DalRestApiV1.BASE_PATH + "/**")
                .addOpenApiCustomizer(openApi -> openApi.info(buildInfo()));
            groupCustomizers.orderedStream().forEach(builder::addOpenApiCustomizer);
            return builder.build();
        }

        Info buildInfo() {
            return new Info()
                .title(INFO_TITLE)
                .version(versionProvider.getVersion())
                .contact(buildContact())
                .license(buildLicense());
        }

        Contact buildContact() {
            return new Contact()
                .name(CONTACT_NAME)
                .email(CONTACT_EMAIL)
                .url(CONTACT_URL);
        }

        License buildLicense() {
            return new License()
                .name(LICENSE_NAME)
                .url(LICENSE_URL);
        }
    }
}
