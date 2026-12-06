package com.paganbit.telaio.metrics.store;

import com.paganbit.telaio.core.adapter.DalOperationType;
import com.paganbit.telaio.metrics.model.DalMetricsBucket;
import com.paganbit.telaio.metrics.model.DalMetricsStats;
import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.Collection;

/**
 * Merges {@link DalMetricsBucket}s into {@link DalMetricsStats}.
 *
 * @author Marco Pagan
 * @since 1.0.0
 */
public interface DalMetricsBucketMerger {

    /**
     * Merges buckets into one statistics view.
     *
     * @param dalName   the name of the DAL
     * @param operation the operation, or {@code null} when merging across operations
     * @param from      the start of the range, inclusive
     * @param to        the end of the range, exclusive
     * @param buckets   the buckets of the range, possibly empty
     * @return the statistics, all zero when {@code buckets} is empty
     */
    DalMetricsStats merge(
        String dalName,
        @Nullable DalOperationType operation,
        Instant from,
        Instant to,
        Collection<DalMetricsBucket> buckets
    );
}
