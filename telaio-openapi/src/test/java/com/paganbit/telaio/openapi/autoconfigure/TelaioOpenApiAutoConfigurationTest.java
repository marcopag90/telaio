package com.paganbit.telaio.openapi.autoconfigure;

import com.paganbit.telaio.core.json.JsonPropertyPathResolver;
import com.paganbit.telaio.core.registry.DalManager;
import com.paganbit.telaio.openapi.customizer.DalOpenApiCustomizer;
import com.paganbit.telaio.openapi.generator.DalPathsGenerator;
import com.paganbit.telaio.openapi.generator.FilterParameterDescriber;
import com.paganbit.telaio.openapi.introspection.DalEntitySchemaResolver;
import com.paganbit.telaio.web.channel.DalRestChannelDefinition;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.jackson.autoconfigure.JacksonAutoConfiguration;
import org.springframework.boot.test.context.FilteredClassLoader;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

/**
 * Unit tests for {@link TelaioOpenApiAutoConfiguration}: the conditions under which the beans are
 * registered.
 */
class TelaioOpenApiAutoConfigurationTest {

    private final WebApplicationContextRunner contextRunner = new WebApplicationContextRunner()
        .withConfiguration(AutoConfigurations.of(
            JacksonAutoConfiguration.class, TelaioOpenApiAutoConfiguration.class))
        .withBean(JsonPropertyPathResolver.class,
            () -> new JsonPropertyPathResolver(JsonMapper.builder().build()));

    @Test
    void byDefault_withDalManager_registersTheBeans() {
        contextRunner
            .withBean(DalManager.class, () -> mock(DalManager.class))
            .withBean(DalRestChannelDefinition.class, DalRestChannelDefinition::new)
            .run(context -> {
                assertThat(context).hasSingleBean(DalOpenApiCustomizer.class);
                assertThat(context).hasSingleBean(DalPathsGenerator.class);
                assertThat(context).hasSingleBean(FilterParameterDescriber.class);
                assertThat(context).hasSingleBean(DalEntitySchemaResolver.class);
            });
    }

    @Test
    void disabled_registersNoCustomizer() {
        contextRunner
            .withBean(DalManager.class, () -> mock(DalManager.class))
            .withBean(DalRestChannelDefinition.class, DalRestChannelDefinition::new)
            .withPropertyValues("telaio.openapi.enabled=false")
            .run(context -> assertThat(context).doesNotHaveBean(DalOpenApiCustomizer.class));
    }

    @Test
    void withoutRestChannelDefinition_registersNoCustomizer() {
        contextRunner
            .withBean(DalManager.class, () -> mock(DalManager.class))
            .run(context -> {
                assertThat(context).doesNotHaveBean(DalOpenApiCustomizer.class);
                assertThat(context).hasSingleBean(DalPathsGenerator.class);
            });
    }

    @Test
    void withoutSpringdoc_registersNoCustomizer() {
        contextRunner
            .withClassLoader(new FilteredClassLoader("org.springdoc"))
            .withBean(DalManager.class, () -> mock(DalManager.class))
            .withBean(DalRestChannelDefinition.class, DalRestChannelDefinition::new)
            .run(context -> {
                assertThat(context).hasNotFailed();
                assertThat(context).doesNotHaveBean(DalOpenApiCustomizer.class);
            });
    }

    @Test
    void withoutDalManager_registersNoCustomizer() {
        contextRunner.run(context -> assertThat(context).doesNotHaveBean(DalOpenApiCustomizer.class));
    }

    @Test
    void customCustomizer_replacesTheDefault() {
        DalOpenApiCustomizer custom = mock(DalOpenApiCustomizer.class);
        contextRunner
            .withBean(DalManager.class, () -> mock(DalManager.class))
            .withBean(DalRestChannelDefinition.class, DalRestChannelDefinition::new)
            .withBean(DalOpenApiCustomizer.class, () -> custom)
            .run(context -> assertThat(context.getBean(DalOpenApiCustomizer.class)).isSameAs(custom));
    }

    @Test
    void nonServletContext_doesNotLoadTheAutoconfiguration() {
        new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(TelaioOpenApiAutoConfiguration.class))
            .withBean(DalManager.class, () -> mock(DalManager.class))
            .withBean(DalRestChannelDefinition.class, DalRestChannelDefinition::new)
            .run(context -> assertThat(context).doesNotHaveBean(DalOpenApiCustomizer.class));
    }
}
