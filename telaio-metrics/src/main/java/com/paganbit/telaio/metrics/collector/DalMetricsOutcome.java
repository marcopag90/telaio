package com.paganbit.telaio.metrics.collector;

/**
 * How a measured DAL invocation ended.
 *
 * @author Marco Pagan
 * @since 1.0.0
 */
public enum DalMetricsOutcome {

    /**
     * The invocation completed normally.
     */
    SUCCESS,

    /**
     * The invocation failed because of the caller: a validation failure, a missing entity, or a conflict.
     */
    CLIENT_ERROR,

    /**
     * The invocation failed because of the service.
     */
    ERROR
}
