package com.paganbit.telaio.metrics.autoconfigure;

import com.paganbit.telaio.metrics.store.jdbc.JdbcDalMetricsStore;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.jspecify.annotations.Nullable;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

/**
 * Configuration properties of telaio-metrics, bound to the {@code telaio.metrics} prefix.
 *
 * @author Marco Pagan
 * @since 1.0.0
 */
@ConfigurationProperties("telaio.metrics")
@Validated
public class TelaioMetricsProperties {

    /**
     * Whether metrics are collected.
     */
    private boolean enabled = true;

    /**
     * The length of one aggregation window.
     */
    @NotNull
    private Duration bucketDuration = Duration.ofMinutes(1);

    /**
     * How often the completed buckets are flushed to the stores.
     */
    @NotNull
    private Duration flushInterval = Duration.ofMinutes(1);

    @Valid
    private final Histogram histogram = new Histogram();

    @Valid
    private final InMemory inMemory = new InMemory();

    @Valid
    private final Jdbc jdbc = new Jdbc();

    @Valid
    private final Micrometer micrometer = new Micrometer();

    @Valid
    private final InHouse inHouse = new InHouse();

    @Valid
    private final Endpoint endpoint = new Endpoint();

    /**
     * Returns whether metrics are collected.
     *
     * @return {@code true} to collect metrics, the default
     */
    public boolean isEnabled() {
        return enabled;
    }

    /**
     * Sets whether metrics are collected.
     *
     * @param enabled {@code true} to collect metrics
     */
    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    /**
     * Returns the length of one aggregation window.
     *
     * @return the window length, one minute by default
     */
    public Duration getBucketDuration() {
        return bucketDuration;
    }

    /**
     * Sets the length of one aggregation window.
     *
     * @param bucketDuration the window length
     */
    public void setBucketDuration(Duration bucketDuration) {
        this.bucketDuration = bucketDuration;
    }

    /**
     * Returns how often the completed buckets are flushed to the stores.
     *
     * @return the flush interval, one minute by default
     */
    public Duration getFlushInterval() {
        return flushInterval;
    }

    /**
     * Sets how often the completed buckets are flushed to the stores.
     *
     * @param flushInterval the flush interval
     */
    public void setFlushInterval(Duration flushInterval) {
        this.flushInterval = flushInterval;
    }

    /**
     * Returns the settings of the latency histogram scale.
     *
     * @return the histogram settings
     */
    public Histogram getHistogram() {
        return histogram;
    }

    /**
     * Returns the settings of the in-memory store.
     *
     * @return the in-memory store settings
     */
    public InMemory getInMemory() {
        return inMemory;
    }

    /**
     * Returns the settings of the JDBC store.
     *
     * @return the JDBC store settings
     */
    public Jdbc getJdbc() {
        return jdbc;
    }

    /**
     * Returns the settings of the Micrometer recorder.
     *
     * @return the Micrometer settings
     */
    public Micrometer getMicrometer() {
        return micrometer;
    }

    /**
     * Returns the settings of the in-house pipeline.
     *
     * @return the in-house settings
     */
    public InHouse getInHouse() {
        return inHouse;
    }

    /**
     * Returns the settings of the {@code telaiometrics} actuator endpoint.
     *
     * @return the endpoint settings
     */
    public Endpoint getEndpoint() {
        return endpoint;
    }

    /**
     * Settings of the latency histogram scale.
     *
     * <p>Histograms already stored keep the scale they were recorded with. After a change of the bucket count,
     * they are left out of the percentiles but still count toward the count, min, max, and mean.
     * After a change of the first upper bound or the growth factor, they stay in the percentiles,
     * which become inaccurate.</p>
     */
    public static class Histogram {

        /**
         * The upper bound of the first bucket.
         */
        @NotNull
        private Duration firstUpperBound = Duration.ofMillis(1);

        /**
         * The geometric growth factor between consecutive bucket bounds.
         */
        @DecimalMin(value = "1.0", inclusive = false)
        private double growthFactor = 2.0;

        /**
         * The number of buckets, including the overflow bucket.
         */
        @Min(2)
        private int bucketCount = 20;

        /**
         * The quantiles computed when merging buckets into statistics, each in {@code (0.0, 1.0]}.
         */
        @NotEmpty
        private List<@DecimalMin(value = "0.0", inclusive = false) @DecimalMax("1.0") Double> quantiles =
            new ArrayList<>(List.of(0.5, 0.9, 0.95, 0.99));

        /**
         * Returns the upper bound of the first bucket.
         *
         * @return the first upper bound, one millisecond by default
         */
        public Duration getFirstUpperBound() {
            return firstUpperBound;
        }

        /**
         * Sets the upper bound of the first bucket.
         *
         * @param firstUpperBound the first upper bound
         */
        public void setFirstUpperBound(Duration firstUpperBound) {
            this.firstUpperBound = firstUpperBound;
        }

        /**
         * Returns the geometric growth factor between consecutive bucket bounds.
         *
         * @return the growth factor, {@code 2.0} by default
         */
        public double getGrowthFactor() {
            return growthFactor;
        }

        /**
         * Sets the geometric growth factor between consecutive bucket bounds.
         *
         * @param growthFactor the growth factor, greater than 1
         */
        public void setGrowthFactor(double growthFactor) {
            this.growthFactor = growthFactor;
        }

        /**
         * Returns the number of buckets, including the overflow bucket.
         *
         * @return the bucket count, 20 by default
         */
        public int getBucketCount() {
            return bucketCount;
        }

        /**
         * Sets the number of buckets, including the overflow bucket.
         *
         * @param bucketCount the bucket count, at least 2
         */
        public void setBucketCount(int bucketCount) {
            this.bucketCount = bucketCount;
        }

        /**
         * Returns the quantiles computed when merging buckets into statistics.
         *
         * @return the quantiles, {@code 0.5}, {@code 0.9}, {@code 0.95}, and {@code 0.99} by default
         */
        public List<Double> getQuantiles() {
            return quantiles;
        }

        /**
         * Sets the quantiles computed when merging buckets into statistics.
         *
         * @param quantiles the quantiles, each in {@code (0.0, 1.0]}
         */
        public void setQuantiles(List<Double> quantiles) {
            this.quantiles = quantiles;
        }
    }

    /**
     * Settings of the in-memory store.
     */
    public static class InMemory {

        /**
         * How long the buckets are retained.
         */
        @NotNull
        private Duration retention = Duration.ofHours(24);

        /**
         * The maximum number of retained buckets; the oldest are evicted first.
         */
        @Positive
        private int maxBuckets = 10_000;

        /**
         * Returns how long the buckets are retained.
         *
         * @return the retention, 24 hours by default
         */
        public Duration getRetention() {
            return retention;
        }

        /**
         * Sets how long the buckets are retained.
         *
         * @param retention the retention
         */
        public void setRetention(Duration retention) {
            this.retention = retention;
        }

        /**
         * Returns the maximum number of retained buckets.
         *
         * @return the maximum, 10000 by default
         */
        public int getMaxBuckets() {
            return maxBuckets;
        }

        /**
         * Sets the maximum number of retained buckets.
         *
         * @param maxBuckets the maximum, positive
         */
        public void setMaxBuckets(int maxBuckets) {
            this.maxBuckets = maxBuckets;
        }
    }

    /**
     * Settings of the JDBC store.
     */
    public static class Jdbc {

        /**
         * Whether the JDBC store is used when a DataSource is available.
         */
        private boolean enabled = true;

        /**
         * The name of the metrics table: a plain, unqualified SQL identifier.
         */
        @NotBlank
        @Pattern(
            regexp = JdbcDalMetricsStore.TABLE_NAME_PATTERN,
            message = "must be a plain, unqualified SQL identifier (e.g. telaio_metrics_bucket)")
        private String tableName = "telaio_metrics_bucket";

        /**
         * When the table is created.
         */
        @NotNull
        private SchemaInitialization initializeSchema = SchemaInitialization.EMBEDDED;

        /**
         * How long the persisted buckets are retained.
         */
        @NotNull
        private Duration retention = Duration.ofDays(7);

        /**
         * How often the expired rows are deleted, per instance.
         */
        @NotNull
        private Duration cleanupInterval = Duration.ofHours(1);

        /**
         * The database platform of the schema script, such as {@code postgresql}; detected from the
         * DataSource when unset.
         */
        private @Nullable String platform;

        /**
         * Returns whether the JDBC store is used when a DataSource is available.
         *
         * @return {@code true} to use the JDBC store, the default
         */
        public boolean isEnabled() {
            return enabled;
        }

        /**
         * Sets whether the JDBC store is used when a DataSource is available.
         *
         * @param enabled {@code true} to use the JDBC store
         */
        public void setEnabled(boolean enabled) {
            this.enabled = enabled;
        }

        /**
         * Returns the name of the metrics table.
         *
         * @return the table name, {@code telaio_metrics_bucket} by default
         */
        public String getTableName() {
            return tableName;
        }

        /**
         * Sets the name of the metrics table.
         *
         * @param tableName the table name, a plain, unqualified SQL identifier
         */
        public void setTableName(String tableName) {
            this.tableName = tableName;
        }

        /**
         * Returns when the table is created.
         *
         * @return the initialization mode, {@link SchemaInitialization#EMBEDDED} by default
         */
        public SchemaInitialization getInitializeSchema() {
            return initializeSchema;
        }

        /**
         * Sets when the table is created.
         *
         * @param initializeSchema the initialization mode
         */
        public void setInitializeSchema(SchemaInitialization initializeSchema) {
            this.initializeSchema = initializeSchema;
        }

        /**
         * Returns how long the persisted buckets are retained.
         *
         * @return the retention, seven days by default
         */
        public Duration getRetention() {
            return retention;
        }

        /**
         * Sets how long the persisted buckets are retained.
         *
         * @param retention the retention
         */
        public void setRetention(Duration retention) {
            this.retention = retention;
        }

        /**
         * Returns how often the expired rows are deleted.
         *
         * @return the cleanup interval, one hour by default
         */
        public Duration getCleanupInterval() {
            return cleanupInterval;
        }

        /**
         * Sets how often the expired rows are deleted.
         *
         * @param cleanupInterval the cleanup interval
         */
        public void setCleanupInterval(Duration cleanupInterval) {
            this.cleanupInterval = cleanupInterval;
        }

        /**
         * Returns the database platform of the schema script.
         *
         * @return the platform, or {@code null} to detect it from the DataSource
         */
        public @Nullable String getPlatform() {
            return platform;
        }

        /**
         * Sets the database platform of the schema script.
         *
         * @param platform the platform, or {@code null} to detect it from the DataSource
         */
        public void setPlatform(@Nullable String platform) {
            this.platform = platform;
        }

        /**
         * When the metrics table is created.
         */
        public enum SchemaInitialization {
            /**
             * Only when the DataSource is an embedded database.
             */
            EMBEDDED,
            /**
             * Always.
             */
            ALWAYS,
            /**
             * Never.
             */
            NEVER
        }
    }

    /**
     * Settings of the Micrometer recorder.
     */
    public static class Micrometer {

        /**
         * Whether the invocations are recorded into a Micrometer {@code MeterRegistry}. Requires Micrometer
         * on the classpath and a {@code MeterRegistry} bean.
         */
        private boolean enabled = false;

        /**
         * The name of the Micrometer timer.
         */
        @NotBlank
        private String metricName = "telaio.dal.operation";

        /**
         * Returns whether the invocations are recorded into a Micrometer {@code MeterRegistry}.
         *
         * @return {@code true} to record into Micrometer, {@code false} by default
         */
        public boolean isEnabled() {
            return enabled;
        }

        /**
         * Sets whether the invocations are recorded into a Micrometer {@code MeterRegistry}.
         *
         * @param enabled {@code true} to record into Micrometer
         */
        public void setEnabled(boolean enabled) {
            this.enabled = enabled;
        }

        /**
         * Returns the name of the Micrometer timer.
         *
         * @return the timer name, {@code telaio.dal.operation} by default
         */
        public String getMetricName() {
            return metricName;
        }

        /**
         * Sets the name of the Micrometer timer.
         *
         * @param metricName the timer name
         */
        public void setMetricName(String metricName) {
            this.metricName = metricName;
        }
    }

    /**
     * Settings of the in-house pipeline: aggregator, flush scheduler, store, and endpoint.
     */
    public static class InHouse {

        /**
         * Whether the in-house pipeline is active. Unset means active unless the Micrometer recorder is
         * enabled.
         */
        private @Nullable Boolean enabled;

        /**
         * Returns whether the in-house pipeline is active.
         *
         * @return {@code true} or {@code false} when set, or {@code null} for active unless the Micrometer
         * recorder is enabled
         */
        public @Nullable Boolean getEnabled() {
            return enabled;
        }

        /**
         * Sets whether the in-house pipeline is active.
         *
         * @param enabled {@code true} or {@code false}, or {@code null} for active unless the Micrometer
         *                recorder is enabled
         */
        public void setEnabled(@Nullable Boolean enabled) {
            this.enabled = enabled;
        }
    }

    /**
     * Settings of the {@code telaiometrics} actuator endpoint.
     */
    public static class Endpoint {

        /**
         * The time range of a request without {@code from} and {@code to}.
         */
        @NotNull
        private Duration defaultRange = Duration.ofHours(1);

        /**
         * The default size of the slowest-operations ranking.
         */
        @Positive
        private int topN = 10;

        /**
         * Returns the time range of a request without {@code from} and {@code to}.
         *
         * @return the default range, one hour by default
         */
        public Duration getDefaultRange() {
            return defaultRange;
        }

        /**
         * Sets the time range of a request without {@code from} and {@code to}.
         *
         * @param defaultRange the default range
         */
        public void setDefaultRange(Duration defaultRange) {
            this.defaultRange = defaultRange;
        }

        /**
         * Returns the default size of the slowest-operations ranking.
         *
         * @return the size, 10 by default
         */
        public int getTopN() {
            return topN;
        }

        /**
         * Sets the default size of the slowest-operations ranking.
         *
         * @param topN the size, positive
         */
        public void setTopN(int topN) {
            this.topN = topN;
        }
    }
}
