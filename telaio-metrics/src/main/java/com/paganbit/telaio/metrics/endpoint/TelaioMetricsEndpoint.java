package com.paganbit.telaio.metrics.endpoint;

import com.paganbit.telaio.core.adapter.DalOperationType;
import com.paganbit.telaio.metrics.autoconfigure.TelaioMetricsProperties;
import com.paganbit.telaio.metrics.store.DalMetricsQueryService;
import org.jspecify.annotations.Nullable;
import org.springframework.boot.actuate.endpoint.annotation.Endpoint;
import org.springframework.boot.actuate.endpoint.annotation.ReadOperation;
import org.springframework.boot.actuate.endpoint.annotation.Selector;
import org.springframework.util.StringUtils;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * The actuator endpoint exposing the usage and latency statistics of the DALs, at id
 * {@code telaiometrics}.
 *
 * <p>Each read operation accepts an optional ISO-8601 range: {@code to} defaults to now and {@code from} to
 * the configured default range before {@code to}. Durations are in milliseconds.</p>
 *
 * @author Marco Pagan
 * @since 1.0.0
 */
@Endpoint(id = "telaiometrics")
public class TelaioMetricsEndpoint {

    private final DalMetricsQueryService queryService;
    private final TelaioMetricsProperties.Endpoint properties;
    private final Clock clock;

    /**
     * Creates the endpoint.
     *
     * @param queryService the query service of the statistics
     * @param properties   the endpoint settings
     * @param clock        the clock of the default range
     */
    public TelaioMetricsEndpoint(
        DalMetricsQueryService queryService,
        TelaioMetricsProperties.Endpoint properties,
        Clock clock
    ) {
        this.queryService = queryService;
        this.properties = properties;
        this.clock = clock;
    }

    /**
     * Returns every DAL with activity in the range, and the slowest operations.
     *
     * @param from the start of the range, or {@code null} for the default
     * @param to   the end of the range, or {@code null} for now
     * @param top  the size of the slowest ranking, or {@code null} for the configured default
     * @return the overview
     * @throws java.time.format.DateTimeParseException when a bound is not ISO-8601
     */
    @ReadOperation
    public MetricsViews.OverviewView overview(
        @Nullable String from,
        @Nullable String to,
        @Nullable Integer top
    ) {
        Range range = resolveRange(from, to);
        int limit = top != null ? top : properties.getTopN();

        List<MetricsViews.DalSummaryView> dals = queryService.dalNames(range.from(), range.to()).stream()
            .map(name -> new MetricsViews.DalSummaryView(name,
                MetricsViews.StatsView.of(queryService.stats(name, null, range.from(), range.to()))))
            .toList();

        List<MetricsViews.OperationRankView> slowest =
            queryService.topSlowest(limit, range.from(), range.to()).stream()
                .map(stats -> new MetricsViews.OperationRankView(
                    stats.dalName(), stats.operation(), MetricsViews.StatsView.of(stats)))
                .toList();

        return new MetricsViews.OverviewView(range.from(), range.to(), dals, slowest);
    }

    /**
     * Returns the figures of one DAL, overall and per operation.
     *
     * @param dalName the name of the DAL
     * @param from    the start of the range, or {@code null} for the default
     * @param to      the end of the range, or {@code null} for now
     * @return the DAL view
     * @throws java.time.format.DateTimeParseException when a bound is not ISO-8601
     */
    @ReadOperation
    public MetricsViews.DalView dal(
        @Selector String dalName,
        @Nullable String from,
        @Nullable String to
    ) {
        Range range = resolveRange(from, to);
        Map<DalOperationType, MetricsViews.StatsView> operations =
            queryService
                .statsByOperation(dalName, range.from(), range.to()).entrySet().stream()
                .collect(Collectors.toMap(Map.Entry::getKey,
                    entry -> MetricsViews.StatsView.of(entry.getValue())));
        MetricsViews.StatsView overall =
            MetricsViews.StatsView.of(queryService.stats(dalName, null, range.from(), range.to()));
        return new MetricsViews.DalView(dalName, range.from(), range.to(), overall, operations);
    }

    /**
     * Returns the figures of one DAL operation.
     *
     * @param dalName   the name of the DAL
     * @param operation the operation, in any case
     * @param from      the start of the range, or {@code null} for the default
     * @param to        the end of the range, or {@code null} for now
     * @return the operation view
     * @throws java.time.format.DateTimeParseException when a bound is not ISO-8601
     * @throws IllegalArgumentException when the operation is not a DAL operation
     */
    @ReadOperation
    public MetricsViews.OperationView operation(
        @Selector String dalName,
        @Selector String operation,
        @Nullable String from,
        @Nullable String to
    ) {
        Range range = resolveRange(from, to);
        DalOperationType operationType = DalOperationType.valueOf(operation.toUpperCase());
        MetricsViews.StatsView stats = MetricsViews.StatsView.of(
            queryService.stats(dalName, operationType, range.from(), range.to()));
        return new MetricsViews.OperationView(
            dalName, operationType, range.from(), range.to(), stats);
    }

    private Range resolveRange(
        @Nullable String from,
        @Nullable String to
    ) {
        Instant now = clock.instant();
        Instant resolvedTo = StringUtils.hasText(to) ? Instant.parse(to) : now;
        Instant resolvedFrom = StringUtils.hasText(from)
            ? Instant.parse(from)
            : resolvedTo.minus(properties.getDefaultRange());
        return new Range(resolvedFrom, resolvedTo);
    }

    private record Range(Instant from, Instant to) {
    }
}
