package com.paganbit.telaio.metrics.store;

import com.paganbit.telaio.core.adapter.DalOperationType;
import com.paganbit.telaio.metrics.model.DalMetricsBucket;
import com.paganbit.telaio.metrics.model.DalMetricsStats;
import com.paganbit.telaio.metrics.model.LatencyHistogramScale;
import org.jspecify.annotations.Nullable;

import java.time.Duration;
import java.time.Instant;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * {@link DalMetricsBucketMerger} that adds counts and sums, combines min and max, and adds the histograms
 * element-wise.
 *
 * <p>A bucket whose histogram length differs from the {@link LatencyHistogramScale} contributes its scalar
 * statistics but not its histogram.</p>
 *
 * @author Marco Pagan
 * @since 1.0.0
 */
public class DefaultDalMetricsBucketMerger implements DalMetricsBucketMerger {

    private final LatencyHistogramScale scale;
    private final List<Double> quantiles;

    /**
     * Creates the merger.
     *
     * @param scale     the scale of the histograms
     * @param quantiles the quantiles of the computed percentiles
     */
    public DefaultDalMetricsBucketMerger(LatencyHistogramScale scale, List<Double> quantiles) {
        this.scale = scale;
        this.quantiles = List.copyOf(quantiles);
    }

    @Override
    public DalMetricsStats merge(
        String dalName,
        @Nullable DalOperationType operation,
        Instant from,
        Instant to,
        Collection<DalMetricsBucket> buckets
    ) {
        long count = 0;
        long errorCount = 0;
        long clientErrorCount = 0;
        long totalNanos = 0;
        long minNanos = Long.MAX_VALUE;
        long maxNanos = Long.MIN_VALUE;
        long[] histogram = new long[scale.bucketCount()];

        for (DalMetricsBucket bucket : buckets) {
            if (bucket.count() == 0) {
                continue;
            }
            count += bucket.count();
            errorCount += bucket.errorCount();
            clientErrorCount += bucket.clientErrorCount();
            totalNanos += bucket.totalDurationNanos();
            minNanos = Math.min(minNanos, bucket.minDurationNanos());
            maxNanos = Math.max(maxNanos, bucket.maxDurationNanos());
            long[] counts = bucket.histogramCounts();
            if (counts.length == histogram.length) {
                for (int i = 0; i < histogram.length; i++) {
                    histogram[i] += counts[i];
                }
            }
        }

        if (count == 0) {
            return new DalMetricsStats(dalName, operation, from, to, 0, 0, 0,
                Duration.ZERO, Duration.ZERO, Duration.ZERO, Duration.ZERO, Map.of());
        }

        Map<Double, Duration> percentiles = new LinkedHashMap<>();
        for (double quantile : quantiles) {
            percentiles.put(quantile, scale.percentile(histogram, quantile));
        }
        return new DalMetricsStats(
            dalName,
            operation,
            from,
            to,
            count,
            errorCount,
            clientErrorCount,
            Duration.ofNanos(totalNanos),
            Duration.ofNanos(minNanos),
            Duration.ofNanos(maxNanos),
            Duration.ofNanos(totalNanos / count),
            Map.copyOf(percentiles)
        );
    }
}
