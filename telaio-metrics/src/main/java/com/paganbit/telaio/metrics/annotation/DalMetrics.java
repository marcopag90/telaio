package com.paganbit.telaio.metrics.annotation;

import com.paganbit.telaio.core.adapter.DalOperationType;

import java.lang.annotation.*;

/**
 * Enables metrics collection of a DAL.
 *
 * <p>Metrics are collected for every DAL by default.
 * The global switch is the {@code telaio.metrics.enabled} property.</p>
 *
 * @author Marco Pagan
 * @since 1.0.0
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface DalMetrics {

    /**
     * Returns whether metrics are collected for the DAL.
     *
     * @return {@code true} to collect metrics, the default
     */
    boolean enabled() default true;

    /**
     * Returns the operations to measure.
     *
     * @return the measured operations, or empty for all of them
     */
    DalOperationType[] operations() default {};
}
