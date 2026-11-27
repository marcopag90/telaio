package com.paganbit.telaio.metrics.autoconfigure;

import org.springframework.context.annotation.Condition;
import org.springframework.context.annotation.ConditionContext;
import org.springframework.core.type.AnnotatedTypeMetadata;
import org.springframework.util.ClassUtils;

/**
 * Matches when the in-house metrics pipeline is active.
 *
 * <p>An explicit {@code telaio.metrics.in-house.enabled} decides. Otherwise, the pipeline is active unless
 * {@code telaio.metrics.micrometer.enabled} is {@code true} and Micrometer is on the classpath.</p>
 *
 * @author Marco Pagan
 * @since 1.0.0
 */
public class OnInHouseMetricsCondition implements Condition {

    static final String IN_HOUSE_ENABLED = "telaio.metrics.in-house.enabled";
    static final String MICROMETER_ENABLED = "telaio.metrics.micrometer.enabled";
    static final String METER_REGISTRY_CLASS = "io.micrometer.core.instrument.MeterRegistry";

    @Override
    public boolean matches(ConditionContext context, AnnotatedTypeMetadata metadata) {
        String explicit = context.getEnvironment().getProperty(IN_HOUSE_ENABLED);
        if (explicit != null) {
            return Boolean.parseBoolean(explicit);
        }
        boolean micrometerRequested = Boolean.parseBoolean(
            context.getEnvironment().getProperty(MICROMETER_ENABLED, "false"));
        boolean micrometerOnClasspath =
            ClassUtils.isPresent(METER_REGISTRY_CLASS, context.getClassLoader());
        return !(micrometerRequested && micrometerOnClasspath);
    }
}
