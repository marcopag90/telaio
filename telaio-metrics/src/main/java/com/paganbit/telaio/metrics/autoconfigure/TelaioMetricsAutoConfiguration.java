package com.paganbit.telaio.metrics.autoconfigure;

import com.paganbit.telaio.core.autoconfigure.TelaioCoreAutoConfiguration;
import com.paganbit.telaio.metrics.annotation.TelaioMetricsDataSource;
import com.paganbit.telaio.metrics.annotation.TelaioMetricsTransactionManager;
import com.paganbit.telaio.metrics.collector.*;
import com.paganbit.telaio.metrics.model.LatencyHistogramScale;
import com.paganbit.telaio.metrics.store.DalMetricsBucketMerger;
import com.paganbit.telaio.metrics.store.DalMetricsStore;
import com.paganbit.telaio.metrics.store.DefaultDalMetricsBucketMerger;
import com.paganbit.telaio.metrics.store.InMemoryDalMetricsStore;
import com.paganbit.telaio.metrics.store.jdbc.JdbcDalMetricsSchemaInitializer;
import com.paganbit.telaio.metrics.store.jdbc.JdbcDalMetricsStore;
import io.micrometer.core.instrument.MeterRegistry;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.BeanFactoryUtils;
import org.springframework.beans.factory.ListableBeanFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Conditional;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.JdbcTransactionManager;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import javax.sql.DataSource;
import java.time.Clock;
import java.util.Arrays;
import java.util.List;

/**
 * {@link EnableAutoConfiguration Autoconfiguration} of telaio-metrics.
 *
 * <p>Disabled by {@code telaio.metrics.enabled=false}. The in-house pipeline (aggregator, flush scheduler,
 * and store) is registered under {@link OnInHouseMetricsCondition}: the store is the JDBC one when Spring
 * JDBC and a {@link DataSource} are available, the in-memory one otherwise. The Micrometer recorder is
 * registered when {@code telaio.metrics.micrometer.enabled} is {@code true}.</p>
 *
 * @author Marco Pagan
 * @since 1.0.0
 */
@AutoConfiguration(
    after = TelaioCoreAutoConfiguration.class,
    afterName = "org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration"
)
@ConditionalOnProperty(name = "telaio.metrics.enabled", matchIfMissing = true)
@EnableConfigurationProperties(TelaioMetricsProperties.class)
public class TelaioMetricsAutoConfiguration {

    private static final Logger log = LoggerFactory.getLogger(TelaioMetricsAutoConfiguration.class);

    @Bean
    @Conditional(OnInHouseMetricsCondition.class)
    @ConditionalOnMissingBean
    DalMetricsBucketMerger dalMetricsBucketMerger(TelaioMetricsProperties properties) {
        return new DefaultDalMetricsBucketMerger(
            histogramScale(properties),
            properties.getHistogram().getQuantiles()
        );
    }

    @Bean
    @Conditional(OnInHouseMetricsCondition.class)
    @ConditionalOnMissingBean
    DalMetricsAggregator dalMetricsAggregator(TelaioMetricsProperties properties) {
        return new DefaultDalMetricsAggregator(
            histogramScale(properties),
            properties.getBucketDuration(),
            Clock.systemUTC()
        );
    }

    /**
     * Builds the latency histogram scale from the {@code telaio.metrics.histogram.*} properties.
     */
    private static LatencyHistogramScale histogramScale(TelaioMetricsProperties properties) {
        final var histogramProperties = properties.getHistogram();
        return LatencyHistogramScale.of(
            histogramProperties.getFirstUpperBound(),
            histogramProperties.getGrowthFactor(),
            histogramProperties.getBucketCount()
        );
    }

    /**
     * The interceptor provider, registered only when a {@link DalMetricsRecorder} bean exists.
     */
    @Bean
    @ConditionalOnMissingBean
    @ConditionalOnBean(DalMetricsRecorder.class)
    DalMetricsInterceptorProvider dalMetricsInterceptorProvider(List<DalMetricsRecorder> recorders) {
        return new DalMetricsInterceptorProvider(recorders);
    }

    @Bean
    @Conditional(OnInHouseMetricsCondition.class)
    @ConditionalOnMissingBean
    DalMetricsFlushScheduler dalMetricsFlushScheduler(
        DalMetricsAggregator aggregator,
        List<DalMetricsStore> stores,
        TelaioMetricsProperties properties
    ) {
        return new DefaultDalMetricsFlushScheduler(aggregator, stores, properties.getFlushInterval());
    }

    @Bean
    @Conditional(OnInHouseMetricsCondition.class)
    @ConditionalOnMissingBean(DalMetricsStore.class)
    InMemoryDalMetricsStore inMemoryDalMetricsStore(
        DalMetricsBucketMerger merger,
        TelaioMetricsProperties properties
    ) {
        final var inMemoryProperties = properties.getInMemory();
        final var retention = inMemoryProperties.getRetention();
        final var maxBuckets = inMemoryProperties.getMaxBuckets();
        return new InMemoryDalMetricsStore(merger, retention, maxBuckets, Clock.systemUTC());
    }

    /**
     * The JDBC store and its schema initializer, registered when Spring JDBC and a {@link DataSource} are
     * available.
     *
     * <p>The DataSource is the one marked {@link TelaioMetricsDataSource}, or the application's single or
     * {@code @Primary} one. The transaction manager is the one marked {@link TelaioMetricsTransactionManager},
     * or a private {@link JdbcTransactionManager} on that DataSource, which is not registered as a bean.</p>
     */
    // Nested configuration classes are processed before the enclosing bean methods, so this store is
    // registered ahead of the in-memory fallback and wins over it.
    @Configuration(proxyBeanMethods = false)
    @Conditional({OnInHouseMetricsCondition.class, OnMetricsDataSourceCondition.class})
    @ConditionalOnClass(JdbcTemplate.class)
    @ConditionalOnProperty(name = "telaio.metrics.jdbc.enabled", matchIfMissing = true)
    static class JdbcStoreConfiguration {

        @Bean
        @ConditionalOnMissingBean(DalMetricsStore.class)
        JdbcDalMetricsStore jdbcDalMetricsStore(
            @TelaioMetricsDataSource
            ObjectProvider<DataSource> markedDataSourceProvider,
            ObjectProvider<DataSource> dataSourceProvider,
            @TelaioMetricsTransactionManager
            ObjectProvider<PlatformTransactionManager> markedTransactionManagerProvider,
            ListableBeanFactory beanFactory,
            DalMetricsBucketMerger merger,
            TelaioMetricsProperties properties
        ) {
            final var jdbcProperties = properties.getJdbc();
            final var dataSource = resolveMetricsDataSource(markedDataSourceProvider, dataSourceProvider, beanFactory);
            final var jdbcTemplate = new JdbcTemplate(dataSource);
            final var tableName = jdbcProperties.getTableName();
            final var retention = jdbcProperties.getRetention();
            final var transactionManager =
                markedTransactionManagerProvider.getIfAvailable(() -> new JdbcTransactionManager(dataSource));
            final var tx = new TransactionTemplate(transactionManager);
            final var cleanupInterval = jdbcProperties.getCleanupInterval();
            return new JdbcDalMetricsStore(
                jdbcTemplate, merger, tableName, retention, tx, cleanupInterval, Clock.systemUTC());
        }

        @Bean
        @ConditionalOnMissingBean
        JdbcDalMetricsSchemaInitializer jdbcDalMetricsSchemaInitializer(
            @TelaioMetricsDataSource ObjectProvider<DataSource> markedDataSourceProvider,
            ObjectProvider<DataSource> dataSourceProvider,
            ListableBeanFactory beanFactory,
            TelaioMetricsProperties properties
        ) {
            final var dataSource = resolveMetricsDataSource(markedDataSourceProvider, dataSourceProvider, beanFactory);
            return new JdbcDalMetricsSchemaInitializer(dataSource, properties.getJdbc());
        }

        /**
         * Returns the marked DataSource, or the unique or primary one, or fails with the candidates listed.
         */
        private static DataSource resolveMetricsDataSource(
            ObjectProvider<DataSource> markedDataSourceProvider,
            ObjectProvider<DataSource> dataSourceProvider,
            ListableBeanFactory beanFactory
        ) {
            final var marked = markedDataSourceProvider.getIfAvailable();
            if (marked != null) {
                return marked;
            }
            final var unique = dataSourceProvider.getIfUnique();
            if (unique != null) {
                return unique;
            }
            final var candidates =
                BeanFactoryUtils.beanNamesForTypeIncludingAncestors(beanFactory, DataSource.class);
            throw new IllegalStateException(
                "telaio-metrics cannot choose the DataSource for its JDBC store: several DataSource beans "
                    + "are defined " + Arrays.toString(candidates) + " and none is @Primary (or otherwise "
                    + "uniquely resolvable). Mark the "
                    + "one that must hold the metrics table with @TelaioMetricsDataSource (declaring it with "
                    + "defaultCandidate = false keeps it out of the application's own autowiring), or disable "
                    + "the JDBC store with telaio.metrics.jdbc.enabled=false.");
        }
    }

    /**
     * The Micrometer recorder, registered when {@code telaio.metrics.micrometer.enabled} is {@code true} and
     * Micrometer is on the classpath.
     */
    // Activation is a property, not classpath presence: Spring Boot creates a SimpleMeterRegistry whenever
    // Micrometer is present, so keying off presence would hijack applications using it for other metrics.
    @Configuration(proxyBeanMethods = false)
    @ConditionalOnClass(MeterRegistry.class)
    @ConditionalOnProperty(name = "telaio.metrics.micrometer.enabled", havingValue = "true")
    static class MicrometerRecorderConfiguration {

        @Bean
        @ConditionalOnMissingBean
        @Nullable
        MicrometerDalMetricsRecorder micrometerDalMetricsRecorder(
            ObjectProvider<MeterRegistry> meterRegistryProvider,
            TelaioMetricsProperties properties
        ) {
            MeterRegistry meterRegistry = meterRegistryProvider.getIfAvailable();
            if (meterRegistry == null) {
                log.warn("telaio.metrics.micrometer.enabled=true but no MeterRegistry bean is "
                    + "available; DAL metrics will not be recorded. Add a Micrometer registry "
                    + "implementation for your monitoring backend, or set the property back to false.");
                return null;
            }
            return new MicrometerDalMetricsRecorder(
                meterRegistry, properties.getMicrometer().getMetricName());
        }
    }
}
