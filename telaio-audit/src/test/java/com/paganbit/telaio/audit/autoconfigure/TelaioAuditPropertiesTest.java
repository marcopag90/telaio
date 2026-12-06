package com.paganbit.telaio.audit.autoconfigure;

import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Configuration;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link TelaioAuditProperties}: defaults, binding, and the validation of the configuration
 * at context startup.
 */
class TelaioAuditPropertiesTest {

    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
        .withUserConfiguration(PropertiesConfig.class);

    @Configuration
    @EnableConfigurationProperties(TelaioAuditProperties.class)
    static class PropertiesConfig {
    }

    @Test
    void defaults_matchTheDocumentedValues() {
        contextRunner.run(context -> {
            TelaioAuditProperties.Logging logging =
                context.getBean(TelaioAuditProperties.class).getLogging();

            assertThat(logging.getFormat()).isEqualTo(TelaioAuditProperties.Format.TEXT);
            assertThat(logging.getCategory()).isEqualTo("com.paganbit.telaio.audit.AUDIT");
            assertThat(logging.isIncludeMdc()).isTrue();
        });
    }

    @Test
    void customProperties_bind() {
        contextRunner
            .withPropertyValues(
                "telaio.audit.logging.format=JSON",
                "telaio.audit.logging.category=my.audit.category",
                "telaio.audit.logging.include-mdc=false"
            )
            .run(context -> {
                TelaioAuditProperties.Logging logging =
                    context.getBean(TelaioAuditProperties.class).getLogging();

                assertThat(logging.getFormat()).isEqualTo(TelaioAuditProperties.Format.JSON);
                assertThat(logging.getCategory()).isEqualTo("my.audit.category");
                assertThat(logging.isIncludeMdc()).isFalse();
            });
    }

    @Test
    void format_bindsCaseInsensitively() {
        contextRunner
            .withPropertyValues("telaio.audit.logging.format=json")
            .run(context -> assertThat(context.getBean(TelaioAuditProperties.class)
                .getLogging().getFormat()).isEqualTo(TelaioAuditProperties.Format.JSON));
    }

    @Test
    void blankCategory_failsContextStartup() {
        contextRunner
            .withPropertyValues("telaio.audit.logging.category=")
            .run(context -> assertThat(context).hasFailed());
    }

    @Test
    void unknownFormat_failsContextStartup() {
        contextRunner
            .withPropertyValues("telaio.audit.logging.format=xml")
            .run(context -> assertThat(context).hasFailed());
    }
}
