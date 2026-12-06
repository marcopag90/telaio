package com.paganbit.telaio.metrics.collector;

import com.paganbit.telaio.metrics.model.DalMetricsBucket;

import java.util.List;

/**
 * Accumulates the measured invocations over fixed time windows.
 *
 * <p>Implementations must be thread-safe.</p>
 *
 * @author Marco Pagan
 * @since 1.0.0
 */
public interface DalMetricsAggregator extends DalMetricsRecorder {

    /**
     * Removes and returns the buckets of every completed window.
     *
     * @return the completed buckets, or empty
     */
    List<DalMetricsBucket> drainCompleted();

    /**
     * Removes and returns every bucket, including those of the current window.
     *
     * @return all buckets, or empty
     */
    List<DalMetricsBucket> drainAll();
}
