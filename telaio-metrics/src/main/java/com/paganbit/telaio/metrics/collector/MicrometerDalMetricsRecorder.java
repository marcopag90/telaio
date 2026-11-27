package com.paganbit.telaio.metrics.collector;

import com.paganbit.telaio.core.adapter.DalOperationType;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;

import java.util.Locale;
import java.util.concurrent.TimeUnit;

/**
 * {@link DalMetricsRecorder} that records each invocation into a Micrometer {@link Timer}.
 *
 * <p>The timer is tagged with {@code dal}, {@code operation}, and {@code outcome}, the last two in lower
 * case, and publishes a percentile histogram.</p>
 *
 * @author Marco Pagan
 * @since 1.0.0
 */
public class MicrometerDalMetricsRecorder implements DalMetricsRecorder {

    private final MeterRegistry registry;
    private final String metricName;

    /**
     * Creates the recorder.
     *
     * @param registry   the registry of the timer
     * @param metricName the name of the timer
     */
    public MicrometerDalMetricsRecorder(MeterRegistry registry, String metricName) {
        this.registry = registry;
        this.metricName = metricName;
    }

    @Override
    public void doRecord(String dalName, DalOperationType operation, long durationNanos, DalMetricsOutcome outcome) {
        Timer.builder(metricName)
            .tag("dal", dalName)
            .tag("operation", operation.name().toLowerCase(Locale.ROOT))
            .tag("outcome", outcome.name().toLowerCase(Locale.ROOT))
            .publishPercentileHistogram()
            .register(registry)
            .record(durationNanos, TimeUnit.NANOSECONDS);
    }
}
