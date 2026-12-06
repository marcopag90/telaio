package com.paganbit.telaio.metrics.store;

import com.paganbit.telaio.core.adapter.DalOperationType;
import com.paganbit.telaio.metrics.model.DalMetricsBucket;
import com.paganbit.telaio.metrics.model.DalMetricsStats;
import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * Reads the usage and latency statistics over the persisted buckets.
 *
 * <p>Results reflect the flushed buckets only.</p>
 *
 * @author Marco Pagan
 * @since 1.0.0
 */
public interface DalMetricsQueryService {

    /**
     * Returns the names of the DALs with activity in a range.
     *
     * @param from the start of the range, inclusive
     * @param to   the end of the range, exclusive
     * @return the distinct names, sorted
     */
    List<String> dalNames(Instant from, Instant to);

    /**
     * Returns the statistics of a DAL, or of one of its operations, over a range.
     *
     * @param dalName   the name of the DAL
     * @param operation the operation, or {@code null} to merge across all operations
     * @param from      the start of the range, inclusive
     * @param to        the end of the range, exclusive
     * @return the statistics, all zero without activity
     */
    DalMetricsStats stats(String dalName, @Nullable DalOperationType operation, Instant from, Instant to);

    /**
     * Returns the statistics of each operation of a DAL with activity in a range.
     *
     * @param dalName the name of the DAL
     * @param from    the start of the range, inclusive
     * @param to      the end of the range, exclusive
     * @return the statistics keyed by operation
     */
    Map<DalOperationType, DalMetricsStats> statsByOperation(String dalName, Instant from, Instant to);

    /**
     * Returns the DAL operations with activity in a range, by descending mean duration.
     *
     * @param limit the maximum number of entries
     * @param from  the start of the range, inclusive
     * @param to    the end of the range, exclusive
     * @return up to {@code limit} entries, slowest first
     */
    List<DalMetricsStats> topSlowest(int limit, Instant from, Instant to);

    /**
     * Returns the buckets matching the criteria, by bucket start.
     *
     * @param dalName   the name of the DAL, or {@code null} for all DALs
     * @param operation the operation, or {@code null} for all operations
     * @param from      the start of the range, inclusive
     * @param to        the end of the range, exclusive
     * @return the matching buckets
     */
    List<DalMetricsBucket> findBuckets(
        @Nullable String dalName,
        @Nullable DalOperationType operation,
        Instant from,
        Instant to
    );
}
