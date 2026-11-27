package com.paganbit.telaio.metrics.annotation;

import org.springframework.beans.factory.annotation.Qualifier;

import java.lang.annotation.*;

/**
 * Qualifier of the {@link org.springframework.transaction.PlatformTransactionManager} the JDBC metrics
 * store uses for its multi-statement writes.
 *
 * <p>Without a marked bean, the store builds its own JDBC transaction manager on the DataSource it writes
 * to. A marked manager must manage the metrics {@link javax.sql.DataSource}.</p>
 *
 * @author Marco Pagan
 * @see TelaioMetricsDataSource
 * @since 2.0.0
 */
@Target({ElementType.FIELD, ElementType.METHOD, ElementType.PARAMETER, ElementType.TYPE, ElementType.ANNOTATION_TYPE})
@Retention(RetentionPolicy.RUNTIME)
@Documented
@Qualifier
public @interface TelaioMetricsTransactionManager {
}
