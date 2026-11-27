package com.paganbit.telaio.metrics.endpoint;

import com.paganbit.telaio.core.adapter.DalOperationType;
import com.paganbit.telaio.metrics.model.DalMetricsStats;
import org.jspecify.annotations.Nullable;

import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The responses of the {@code telaiometrics} actuator endpoint, with durations in milliseconds.
 *
 * @author Marco Pagan
 * @since 1.0.0
 */
public final class MetricsViews {

    private MetricsViews() {
    }

    /**
     * The usage and latency figures, with durations in milliseconds.
     *
     * @param count            the number of invocations
     * @param errorCount       the invocations that failed because of the service
     * @param clientErrorCount the invocations that failed because of the caller
     * @param meanMs           the average elapsed time
     * @param minMs            the smallest elapsed time
     * @param maxMs            the largest elapsed time
     * @param totalMs          the sum of the elapsed times
     * @param percentilesMs    the latencies keyed by percentile name, such as {@code p99}
     */
    public record StatsView(
        long count,
        long errorCount,
        long clientErrorCount,
        double meanMs,
        double minMs,
        double maxMs,
        double totalMs,
        Map<String, Double> percentilesMs
    ) {
        static StatsView of(DalMetricsStats stats) {
            Map<String, Double> percentiles = new LinkedHashMap<>();
            stats.percentiles().entrySet().stream()
                .sorted(Map.Entry.comparingByKey())
                .forEach(e -> percentiles.put(quantileKey(e.getKey()), toMillis(e.getValue())));
            return new StatsView(
                stats.count(),
                stats.errorCount(),
                stats.clientErrorCount(),
                toMillis(stats.mean()),
                toMillis(stats.min()),
                toMillis(stats.max()),
                toMillis(stats.totalDuration()),
                percentiles);
        }
    }

    /**
     * One row of the overview: a DAL with its figures merged across operations.
     *
     * @param dalName the name of the DAL
     * @param stats   the figures
     */
    public record DalSummaryView(String dalName, StatsView stats) {
    }

    /**
     * One row of the slowest ranking: a DAL operation with its figures.
     *
     * @param dalName   the name of the DAL
     * @param operation the operation
     * @param stats     the figures
     */
    public record OperationRankView(String dalName, DalOperationType operation, StatsView stats) {
    }

    /**
     * The overview: every DAL and the slowest operations.
     *
     * @param from    the start of the range, inclusive
     * @param to      the end of the range, exclusive
     * @param dals    one row per DAL
     * @param slowest the slowest operations, slowest first
     */
    public record OverviewView(
        Instant from,
        Instant to,
        List<DalSummaryView> dals,
        List<OperationRankView> slowest
    ) {
    }

    /**
     * One DAL: its overall figures and those of each operation.
     *
     * @param dalName    the name of the DAL
     * @param from       the start of the range, inclusive
     * @param to         the end of the range, exclusive
     * @param overall    the figures merged across operations
     * @param operations the figures keyed by operation
     */
    public record DalView(
        String dalName,
        Instant from,
        Instant to,
        StatsView overall,
        Map<DalOperationType, StatsView> operations
    ) {
    }

    /**
     * One DAL operation.
     *
     * @param dalName   the name of the DAL
     * @param operation the operation
     * @param from      the start of the range, inclusive
     * @param to        the end of the range, exclusive
     * @param stats     the figures
     */
    public record OperationView(
        String dalName,
        DalOperationType operation,
        Instant from,
        Instant to,
        StatsView stats
    ) {
    }

    static String quantileKey(double quantile) {
        return "p" + (int) Math.round(quantile * 100);
    }

    static double toMillis(@Nullable Duration duration) {
        return duration == null ? 0.0 : duration.toNanos() / 1_000_000.0;
    }
}
