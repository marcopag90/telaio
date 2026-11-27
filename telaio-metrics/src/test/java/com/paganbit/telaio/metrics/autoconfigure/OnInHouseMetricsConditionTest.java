package com.paganbit.telaio.metrics.autoconfigure;

import io.micrometer.core.instrument.MeterRegistry;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.FilteredClassLoader;
import org.springframework.context.annotation.ConditionContext;
import org.springframework.core.type.AnnotatedTypeMetadata;
import org.springframework.mock.env.MockEnvironment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Unit tests for {@link OnInHouseMetricsCondition}: the in-house pipeline is on by default, off when the
 * Micrometer recorder is active, and an explicit property wins.
 */
class OnInHouseMetricsConditionTest {

    private static final ClassLoader WITH_MICROMETER = OnInHouseMetricsConditionTest.class.getClassLoader();
    private static final ClassLoader WITHOUT_MICROMETER = new FilteredClassLoader(MeterRegistry.class);

    @Test
    void byDefault_inHouseIsOn() {
        assertThat(matches(new MockEnvironment(), WITH_MICROMETER)).isTrue();
    }

    @Test
    void micrometerEnabled_withMicrometerOnClasspath_inHouseIsOff() {
        MockEnvironment env = new MockEnvironment()
            .withProperty(OnInHouseMetricsCondition.MICROMETER_ENABLED, "true");
        assertThat(matches(env, WITH_MICROMETER)).isFalse();
    }

    @Test
    void micrometerEnabled_withoutMicrometerOnClasspath_inHouseStaysOn() {
        MockEnvironment env = new MockEnvironment()
            .withProperty(OnInHouseMetricsCondition.MICROMETER_ENABLED, "true");
        assertThat(matches(env, WITHOUT_MICROMETER)).isTrue();
    }

    @Test
    void explicitInHouseTrue_winsOverAnActiveMicrometer() {
        MockEnvironment env = new MockEnvironment()
            .withProperty(OnInHouseMetricsCondition.MICROMETER_ENABLED, "true")
            .withProperty(OnInHouseMetricsCondition.IN_HOUSE_ENABLED, "true");
        assertThat(matches(env, WITH_MICROMETER)).isTrue();
    }

    @Test
    void explicitInHouseFalse_winsWithoutMicrometer() {
        MockEnvironment env = new MockEnvironment()
            .withProperty(OnInHouseMetricsCondition.IN_HOUSE_ENABLED, "false");
        assertThat(matches(env, WITH_MICROMETER)).isFalse();
    }

    private static boolean matches(MockEnvironment environment, ClassLoader classLoader) {
        ConditionContext context = mock(ConditionContext.class);
        when(context.getEnvironment()).thenReturn(environment);
        when(context.getClassLoader()).thenReturn(classLoader);
        return new OnInHouseMetricsCondition().matches(context, mock(AnnotatedTypeMetadata.class));
    }
}
