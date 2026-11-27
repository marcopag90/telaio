package com.paganbit.telaio.metrics.collector;

import com.paganbit.telaio.metrics.model.DalMetricsBucket;
import com.paganbit.telaio.metrics.store.DalMetricsStore;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

/**
 * {@link DalMetricsFlushScheduler} that flushes on a dedicated daemon thread at a fixed interval.
 *
 * <p>On stop, every bucket is flushed. A failing store is logged and does not affect the others.</p>
 *
 * @author Marco Pagan
 * @since 1.0.0
 */
public class DefaultDalMetricsFlushScheduler implements DalMetricsFlushScheduler {

    private static final Logger log = LoggerFactory.getLogger(DefaultDalMetricsFlushScheduler.class);

    private final DalMetricsAggregator aggregator;
    private final List<DalMetricsStore> stores;
    private final Duration flushInterval;

    private final AtomicReference<@Nullable ScheduledExecutorService> executor = new AtomicReference<>(null);

    /**
     * Creates the scheduler.
     *
     * @param aggregator    the aggregator to drain
     * @param stores        the stores of the drained buckets
     * @param flushInterval the interval between flushes, positive
     * @throws IllegalArgumentException when {@code flushInterval} is not positive
     */
    public DefaultDalMetricsFlushScheduler(
        DalMetricsAggregator aggregator,
        List<DalMetricsStore> stores,
        Duration flushInterval
    ) {
        if (flushInterval.isNegative() || flushInterval.isZero()) {
            throw new IllegalArgumentException("flushInterval must be positive");
        }
        this.aggregator = aggregator;
        this.stores = List.copyOf(stores);
        this.flushInterval = flushInterval;
    }

    @Override
    public void start() {
        final var scheduledExecutor = Executors.newSingleThreadScheduledExecutor(task -> {
            Thread thread = new Thread(task, "telaio-metrics-flusher");
            thread.setDaemon(true);
            return thread;
        });
        scheduledExecutor.scheduleAtFixedRate(
            this::flushNow,
            flushInterval.toMillis(),
            flushInterval.toMillis(),
            TimeUnit.MILLISECONDS
        );
        this.executor.set(scheduledExecutor);
    }

    @Override
    public void stop() {
        final var scheduledExecutor = this.executor.getAndSet(null);
        if (scheduledExecutor != null) {
            scheduledExecutor.shutdownNow();
        }
        fanOut(aggregator.drainAll());
    }

    @Override
    public boolean isRunning() {
        return executor.get() != null;
    }

    @Override
    public void flushNow() {
        try {
            fanOut(aggregator.drainCompleted());
        } catch (Exception e) {
            log.error("Failed to drain DAL metrics buckets", e);
        }
    }

    private void fanOut(List<DalMetricsBucket> buckets) {
        if (buckets.isEmpty()) {
            return;
        }
        for (DalMetricsStore store : stores) {
            try {
                store.store(buckets);
            } catch (Exception e) {
                log.error("DAL metrics store [{}] failed to persist {} buckets",
                    store.getClass().getSimpleName(), buckets.size(), e);
            }
        }
    }
}
