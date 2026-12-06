package com.paganbit.telaio.metrics.model;

import com.paganbit.telaio.core.adapter.DalOperationType;
import org.jspecify.annotations.NonNull;

import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.Objects;

/**
 * The statistics of one DAL operation over one collection window.
 *
 * <p>Buckets with the same {@code (bucketStart, dalName, operation)} key are added with {@link #add}.</p>
 *
 * @param bucketStart        the start of the window, inclusive
 * @param bucketDuration     the length of the window
 * @param dalName            the name of the DAL
 * @param operation          the operation
 * @param count              the number of invocations
 * @param errorCount         the invocations that failed because of the service
 * @param clientErrorCount   the invocations that failed because of the caller
 * @param totalDurationNanos the sum of the elapsed times, in nanoseconds
 * @param minDurationNanos   the smallest elapsed time, in nanoseconds
 * @param maxDurationNanos   the largest elapsed time, in nanoseconds
 * @param histogramCounts    the latency histogram counts, one per bucket of the scale, the last being the
 *                           overflow
 * @author Marco Pagan
 * @since 1.0.0
 */
public record DalMetricsBucket(
    Instant bucketStart,
    Duration bucketDuration,
    String dalName,
    DalOperationType operation,
    long count,
    long errorCount,
    long clientErrorCount,
    long totalDurationNanos,
    long minDurationNanos,
    long maxDurationNanos,
    long[] histogramCounts
) {

    /**
     * Returns the sum of this bucket and another with the same key.
     *
     * <p>Counts and sums add, min and max combine, and the histograms add element-wise when their lengths
     * match; otherwise the histogram of this bucket is kept.</p>
     *
     * @param other the bucket to add, with the same key
     * @return the combined bucket
     */
    public DalMetricsBucket add(DalMetricsBucket other) {
        long[] mergedHistogram;
        if (histogramCounts.length == other.histogramCounts.length) {
            mergedHistogram = histogramCounts.clone();
            for (int i = 0; i < mergedHistogram.length; i++) {
                mergedHistogram[i] += other.histogramCounts[i];
            }
        } else {
            mergedHistogram = histogramCounts.clone();
        }
        return new DalMetricsBucket(
            bucketStart,
            bucketDuration,
            dalName,
            operation,
            count + other.count,
            errorCount + other.errorCount,
            clientErrorCount + other.clientErrorCount,
            totalDurationNanos + other.totalDurationNanos,
            Math.min(minDurationNanos, other.minDurationNanos),
            Math.max(maxDurationNanos, other.maxDurationNanos),
            mergedHistogram
        );
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof DalMetricsBucket(
            Instant start, Duration duration, String name,
            DalOperationType operation1, long count1, long errorCount1, long clientErrorCount1,
            long durationNanos, long nanos, long maxDurationNanos1, long[] counts
        ))) return false;
        return count == count1
            && errorCount == errorCount1
            && clientErrorCount == clientErrorCount1
            && totalDurationNanos == durationNanos
            && minDurationNanos == nanos
            && maxDurationNanos == maxDurationNanos1
            && Objects.equals(bucketStart, start)
            && Objects.equals(bucketDuration, duration)
            && Objects.equals(dalName, name)
            && operation == operation1
            && Arrays.equals(histogramCounts, counts);
    }

    @Override
    public int hashCode() {
        return Objects.hash(
            bucketStart, bucketDuration, dalName, operation,
            count, errorCount, clientErrorCount, totalDurationNanos, minDurationNanos,
            maxDurationNanos, Arrays.hashCode(histogramCounts)
        );
    }

    @Override
    public @NonNull String toString() {
        return "DalMetricsBucket[" +
            "bucketStart=" + bucketStart + ", " +
            "bucketDuration=" + bucketDuration + ", " +
            "dalName='" + dalName + "', " +
            "operation=" + operation + ", " +
            "count=" + count + ", " +
            "errorCount=" + errorCount + ", " +
            "clientErrorCount=" + clientErrorCount + ", " +
            "totalDurationNanos=" + totalDurationNanos + ", " +
            "minDurationNanos=" + minDurationNanos + ", " +
            "maxDurationNanos=" + maxDurationNanos + ", " +
            "histogramCounts=" + Arrays.toString(histogramCounts) +
            ']';
    }
}
