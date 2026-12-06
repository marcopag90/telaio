package com.paganbit.telaio.metrics.autoconfigure;

import org.springframework.context.annotation.ConditionContext;
import org.springframework.context.annotation.ConfigurationCondition;
import org.springframework.core.type.AnnotatedTypeMetadata;

import javax.sql.DataSource;

/**
 * Matches when at least one {@link DataSource} bean definition exists,
 * including the beans declared with {@code defaultCandidate = false}.
 *
 * <p>Evaluated in the {@link ConfigurationPhase#REGISTER_BEAN} phase.</p>
 *
 * @author Marco Pagan
 * @since 2.0.0
 */
public class OnMetricsDataSourceCondition implements ConfigurationCondition {

    @Override
    public ConfigurationPhase getConfigurationPhase() {
        return ConfigurationPhase.REGISTER_BEAN;
    }

    @Override
    public boolean matches(ConditionContext context, AnnotatedTypeMetadata metadata) {
        final var beanFactory = context.getBeanFactory();
        if (beanFactory == null) {
            return false;
        }
        return beanFactory.getBeanNamesForType(DataSource.class, true, false).length > 0;
    }
}
