package com.paganbit.telaio.metrics.collector;

import com.paganbit.telaio.core.adapter.DalOperationType;

/**
 * Sink of the measured DAL invocations.
 *
 * <p>Implementations must be thread-safe.</p>
 *
 * @author Marco Pagan
 * @since 1.0.0
 */
public interface DalMetricsRecorder {

    /**
     * Records one invocation.
     *
     * @param dalName       the name of the DAL
     * @param operation     the operation invoked
     * @param durationNanos the elapsed time, in nanoseconds
     * @param outcome       how the invocation ended
     */
    void doRecord(String dalName, DalOperationType operation, long durationNanos, DalMetricsOutcome outcome);
}
