package com.paganbit.telaio.metrics.model;

import com.paganbit.telaio.core.adapter.DalOperationType;
import org.jspecify.annotations.Nullable;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;

/**
 * The usage and latency statistics of a DAL, or of one of its operations, over a time range.
 *
 * <p>Percentiles are interpolated from the merged latency histogram.</p>
 *
 * @param dalName          the name of the DAL
 * @param operation        the operation, or {@code null} when merged across all operations
 * @param from             the start of the range, inclusive
 * @param to               the end of the range, exclusive
 * @param count            the number of invocations
 * @param errorCount       the invocations that failed because of the service
 * @param clientErrorCount the invocations that failed because of the caller
 * @param totalDuration    the sum of the elapsed times
 * @param min              the smallest elapsed time
 * @param max              the largest elapsed time
 * @param mean             the average elapsed time
 * @param percentiles      the latencies keyed by quantile
 * @author Marco Pagan
 * @since 1.0.0
 */
public record DalMetricsStats(
    String dalName,
    @Nullable DalOperationType operation,
    Instant from,
    Instant to,
    long count,
    long errorCount,
    long clientErrorCount,
    Duration totalDuration,
    Duration min,
    Duration max,
    Duration mean,
    Map<Double, Duration> percentiles
) {
}
