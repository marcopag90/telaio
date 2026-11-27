package com.paganbit.telaio.metrics.collector;

import com.paganbit.telaio.core.adapter.DalOperationType;
import com.paganbit.telaio.metrics.model.DalMetricsBucket;
import com.paganbit.telaio.metrics.model.LatencyHistogramScale;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicLongArray;
import java.util.concurrent.atomic.LongAdder;

/**
 * {@link DalMetricsAggregator} that accumulates in memory, without locks, keyed by window, DAL, and
 * operation.
 *
 * @author Marco Pagan
 * @since 1.0.0
 */
public class DefaultDalMetricsAggregator implements DalMetricsAggregator {

    private final ConcurrentHashMap<CellKey, LiveCell> cells = new ConcurrentHashMap<>();
    private final LatencyHistogramScale scale;
    private final Duration bucketDuration;
    private final Clock clock;

    /**
     * Creates the aggregator.
     *
     * @param scale          the scale of the latency histograms
     * @param bucketDuration the length of one window, positive
     * @param clock          the clock of the windows
     * @throws IllegalArgumentException when {@code bucketDuration} is not positive
     */
    public DefaultDalMetricsAggregator(LatencyHistogramScale scale, Duration bucketDuration, Clock clock) {
        if (bucketDuration.isNegative() || bucketDuration.isZero()) {
            throw new IllegalArgumentException("bucketDuration must be positive");
        }
        this.scale = scale;
        this.bucketDuration = bucketDuration;
        this.clock = clock;
    }

    @Override
    public void doRecord(String dalName, DalOperationType operation, long durationNanos, DalMetricsOutcome outcome) {
        CellKey key = new CellKey(currentEpoch(), dalName, operation);
        LiveCell cell = cells.computeIfAbsent(key, k -> new LiveCell(scale.bucketCount()));
        cell.count.increment();
        if (outcome == DalMetricsOutcome.ERROR) {
            cell.errorCount.increment();
        } else if (outcome == DalMetricsOutcome.CLIENT_ERROR) {
            cell.clientErrorCount.increment();
        }
        cell.sumNanos.add(durationNanos);
        cell.minNanos.accumulateAndGet(durationNanos, Math::min);
        cell.maxNanos.accumulateAndGet(durationNanos, Math::max);
        cell.histogram.incrementAndGet(scale.indexOf(durationNanos));
    }

    @Override
    public List<DalMetricsBucket> drainCompleted() {
        return drain(currentEpoch());
    }

    @Override
    public List<DalMetricsBucket> drainAll() {
        return drain(Long.MAX_VALUE);
    }

    private List<DalMetricsBucket> drain(long upToEpochExclusive) {
        List<DalMetricsBucket> drained = new ArrayList<>();
        for (CellKey key : cells.keySet()) {
            if (key.bucketEpoch() < upToEpochExclusive) {
                LiveCell cell = cells.remove(key);
                if (cell != null) {
                    drained.add(toBucket(key, cell));
                }
            }
        }
        return drained;
    }

    private long currentEpoch() {
        return clock.millis() / bucketDuration.toMillis();
    }

    private DalMetricsBucket toBucket(CellKey key, LiveCell cell) {
        long[] histogram = new long[scale.bucketCount()];
        for (int i = 0; i < histogram.length; i++) {
            histogram[i] = cell.histogram.get(i);
        }
        return new DalMetricsBucket(
            Instant.ofEpochMilli(key.bucketEpoch() * bucketDuration.toMillis()),
            bucketDuration,
            key.dalName(),
            key.operation(),
            cell.count.sum(),
            cell.errorCount.sum(),
            cell.clientErrorCount.sum(),
            cell.sumNanos.sum(),
            cell.minNanos.get(),
            cell.maxNanos.get(),
            histogram
        );
    }

    private record CellKey(long bucketEpoch, String dalName, DalOperationType operation) {
    }

    private static final class LiveCell {

        final LongAdder count = new LongAdder();
        final LongAdder errorCount = new LongAdder();
        final LongAdder clientErrorCount = new LongAdder();
        final LongAdder sumNanos = new LongAdder();
        final AtomicLong minNanos = new AtomicLong(Long.MAX_VALUE);
        final AtomicLong maxNanos = new AtomicLong(Long.MIN_VALUE);
        final AtomicLongArray histogram;

        LiveCell(int histogramBuckets) {
            this.histogram = new AtomicLongArray(histogramBuckets);
        }
    }
}
