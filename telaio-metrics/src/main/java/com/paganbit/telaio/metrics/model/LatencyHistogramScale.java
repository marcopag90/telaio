package com.paganbit.telaio.metrics.model;

import java.time.Duration;
import java.util.Arrays;

/**
 * The geometric bucket bounds of a latency histogram.
 *
 * <p>The first {@code bucketCount - 1} buckets have finite upper bounds, growing geometrically from the
 * first one. The last bucket is the overflow, without upper bound. Histograms recorded against the same
 * scale add element-wise.</p>
 *
 * @author Marco Pagan
 * @since 1.0.0
 */
public final class LatencyHistogramScale {

    private final long[] upperBoundsNanos;
    private final int bucketCount;

    private LatencyHistogramScale(long[] upperBoundsNanos, int bucketCount) {
        this.upperBoundsNanos = upperBoundsNanos;
        this.bucketCount = bucketCount;
    }

    /**
     * Creates a scale.
     *
     * @param firstUpperBound the upper bound of the first bucket, positive
     * @param growthFactor    the ratio between consecutive bounds, greater than 1
     * @param bucketCount     the number of buckets, including the overflow one, at least 2
     * @return the scale
     * @throws IllegalArgumentException when an argument is out of range
     */
    public static LatencyHistogramScale of(Duration firstUpperBound, double growthFactor, int bucketCount) {
        if (firstUpperBound.isNegative() || firstUpperBound.isZero()) {
            throw new IllegalArgumentException("firstUpperBound must be positive");
        }
        if (growthFactor <= 1.0) {
            throw new IllegalArgumentException("growthFactor must be greater than 1");
        }
        if (bucketCount < 2) {
            throw new IllegalArgumentException("bucketCount must be at least 2");
        }
        long[] bounds = new long[bucketCount - 1];
        long first = firstUpperBound.toNanos();
        for (int i = 0; i < bounds.length; i++) {
            // Narrowing a double to long saturates at Long.MAX_VALUE, which is the overflow bucket's bound.
            bounds[i] = (long) (first * Math.pow(growthFactor, i));
        }
        return new LatencyHistogramScale(bounds, bucketCount);
    }

    /**
     * Returns the number of buckets, including the overflow one.
     *
     * @return the bucket count
     */
    public int bucketCount() {
        return bucketCount;
    }

    /**
     * Returns the finite upper bounds, in nanoseconds and ascending.
     *
     * @return a copy of the bounds, one per bucket but the overflow one
     */
    public long[] upperBoundsNanos() {
        return upperBoundsNanos.clone();
    }

    /**
     * Returns the index of the bucket containing a duration.
     *
     * @param durationNanos the elapsed time, in nanoseconds
     * @return the index, in {@code [0, bucketCount - 1]}
     */
    public int indexOf(long durationNanos) {
        int idx = Arrays.binarySearch(upperBoundsNanos, durationNanos);
        return idx >= 0 ? idx : Math.clamp((int) (-(long) idx - 1), 0, bucketCount - 1);
    }

    /**
     * Returns the approximate latency at a quantile, interpolated linearly within the containing bucket.
     *
     * <p>Values in the overflow bucket count as the last finite bound.</p>
     *
     * @param counts   the histogram counts, one per bucket
     * @param quantile the quantile, in {@code (0, 1]}
     * @return the latency, or {@link Duration#ZERO} when the histogram is empty
     * @throws IllegalArgumentException when {@code counts} has the wrong length or {@code quantile} is out
     *                                  of range
     */
    public Duration percentile(long[] counts, double quantile) {
        validatePercentileInputs(counts, quantile);
        long total = computeTotal(counts);
        if (total == 0) {
            return Duration.ZERO;
        }
        return findBucketAndInterpolate(counts, quantile * total);
    }

    private void validatePercentileInputs(long[] counts, double quantile) {
        if (counts.length != bucketCount) {
            throw new IllegalArgumentException(
                "counts length " + counts.length + " does not match bucketCount " + bucketCount);
        }
        if (quantile <= 0.0 || quantile > 1.0) {
            throw new IllegalArgumentException("quantile must be in (0, 1]");
        }
    }

    private long computeTotal(long[] counts) {
        long total = 0;
        for (long count : counts) {
            total += count;
        }
        return total;
    }

    private Duration findBucketAndInterpolate(long[] counts, double targetRank) {
        long cumulative = 0;
        for (int i = 0; i < bucketCount; i++) {
            if (counts[i] == 0) {
                continue;
            }
            long previousCumulative = cumulative;
            cumulative += counts[i];
            if (cumulative >= targetRank) {
                if (i == bucketCount - 1) {
                    return Duration.ofNanos(upperBoundsNanos[upperBoundsNanos.length - 1]);
                }
                long lowerBound = i == 0 ? 0 : upperBoundsNanos[i - 1];
                long upperBound = upperBoundsNanos[i];
                double positionInBucket = (targetRank - previousCumulative) / counts[i];
                return Duration.ofNanos(lowerBound + (long) ((upperBound - lowerBound) * positionInBucket));
            }
        }
        return Duration.ofNanos(upperBoundsNanos[upperBoundsNanos.length - 1]);
    }
}
