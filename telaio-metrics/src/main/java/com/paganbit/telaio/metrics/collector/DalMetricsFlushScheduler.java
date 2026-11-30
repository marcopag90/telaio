package com.paganbit.telaio.metrics.collector;

import com.paganbit.telaio.metrics.store.DalMetricsStore;
import org.springframework.context.SmartLifecycle;

/**
 * Drains the {@link DalMetricsAggregator} into the {@link DalMetricsStore}s.
 *
 * <p>Started with the application context. On stop, implementations flush every bucket, including those
 * of the current window.</p>
 *
 * @author Marco Pagan
 * @since 1.0.0
 */
public interface DalMetricsFlushScheduler extends SmartLifecycle {

    /**
     * Drains the completed buckets and stores them.
     * A store joins a transaction of the caller bound to the DataSource of the store.
     */
    void flushNow();
}
