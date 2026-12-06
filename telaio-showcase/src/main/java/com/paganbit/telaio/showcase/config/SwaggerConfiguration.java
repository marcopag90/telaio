package com.paganbit.telaio.showcase.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springdoc.core.models.GroupedOpenApi;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * springdoc configuration of the showcase: HTTP basic security on every operation, and an {@code ACTUATOR}
 * group.
 */
@Configuration
public class SwaggerConfiguration {

    private static final String SCHEME_NAME = "basicAuth";
    private static final String SCHEME = "basic";

    @Bean
    OpenAPI customOpenAPI() {
        return new OpenAPI()
            .components(new Components().addSecuritySchemes(SCHEME_NAME, createSecurityScheme()))
            .addSecurityItem(new SecurityRequirement().addList(SCHEME_NAME));
    }

    /**
     * The {@code ACTUATOR} {@link GroupedOpenApi} group. With {@code telaio.web.openapi.enabled}, springdoc
     * lists only the declared groups, so the actuator endpoints need their own.
     */
    @Bean
    GroupedOpenApi actuatorApi() {
        return GroupedOpenApi.builder()
            .group("ACTUATOR")
            .pathsToMatch("/actuator/**")
            .build();
    }

    private SecurityScheme createSecurityScheme() {
        return new SecurityScheme()
            .name(SCHEME_NAME)
            .type(SecurityScheme.Type.HTTP)
            .scheme(SCHEME);
    }
}
