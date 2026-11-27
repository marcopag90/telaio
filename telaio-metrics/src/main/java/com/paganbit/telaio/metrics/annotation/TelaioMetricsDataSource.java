package com.paganbit.telaio.metrics.annotation;

import org.springframework.beans.factory.annotation.Qualifier;

import java.lang.annotation.*;

/**
 * Qualifier of the {@link javax.sql.DataSource} the JDBC metrics store and its schema initializer use.
 *
 * <p>Without a marked bean, the store uses the application's single or {@code @Primary} DataSource.
 * With several unmarked candidates and no primary one, the autoconfiguration fails at startup.</p>
 *
 * @author Marco Pagan
 * @see TelaioMetricsTransactionManager
 * @since 2.0.0
 */
@Target({ElementType.FIELD, ElementType.METHOD, ElementType.PARAMETER, ElementType.TYPE, ElementType.ANNOTATION_TYPE})
@Retention(RetentionPolicy.RUNTIME)
@Documented
@Qualifier
public @interface TelaioMetricsDataSource {
}
