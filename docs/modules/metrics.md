# Telaio: Metrics Module

The metrics module collects performance statistics for every DAL operation: counts, error rates, and latency
percentiles. Metrics are **on by default**. Use `@DalMetrics` to tune them for a single DAL.

## Purpose

- **Performance monitoring:** measures operation latency (min, max, mean, and percentiles)
- **Reliability tracking:** counts successes and errors per operation
- **Multi-vendor JDBC persistence:** optional persistent storage (PostgreSQL, MySQL, MariaDB, Oracle, SQL Server)
- **Micrometer integration:** exports metrics to Prometheus, CloudWatch, Datadog, and similar systems
- **Actuator endpoint:** built-in `/actuator/telaiometrics` for ad-hoc queries
- **On by default:** metrics are collected unless they are explicitly disabled

## Key Public Types

### Annotations

| Annotation                         | Target                            | Purpose                                                                                                                                                                                                                                                  |
|------------------------------------|-----------------------------------|----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| `@DalMetrics`                      | Class                             | Tunes metrics collection. Attributes: `enabled` (default true) and `operations` (default all). Use `@DalMetrics(enabled=false)` to exclude a DAL.                                                                                                        |
| `@TelaioMetricsDataSource`         | `DataSource` bean                 | Qualifier: the DataSource that the JDBC store and its schema initializer use, when the application has several (for example, metrics on a dedicated schema). See [Choosing the DataSource and transaction manager](#choosing-the-datasource-and-transaction-manager). |
| `@TelaioMetricsTransactionManager` | `PlatformTransactionManager` bean | Qualifier: optional override of the transaction manager that the JDBC store uses for its background writes (JTA and XA setups).                                                                                                                          |

### Core Types

| Type                    | Purpose                                                                                                                                                                                                                                                                                                                                                        |
|-------------------------|----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| `DalMetricsInterceptor` | Channel-agnostic: intercepts every DAL operation to measure latency and count outcomes (SUCCESS, CLIENT_ERROR for validation, not-found, and conflicts, or ERROR for service faults). Classification follows core's fixed `DalFailureKind` taxonomy. Unlike audit, there is no classifier SPI. To customize it, replace the `DalMetricsInterceptorProvider` bean. |
| `DalMetricsRecorder`    | SPI: sink for recording individual operation timings (aggregator and optional Micrometer)                                                                                                                                                                                                                                                                     |
| `DalMetricsAggregator`  | Lock-free in-memory accumulator: buckets timings by 1-minute windows (configurable) and computes percentiles                                                                                                                                                                                                                                                   |

### Storage

| Type                      | Purpose                                                                                        |
|---------------------------|------------------------------------------------------------------------------------------------|
| `DalMetricsStore`         | SPI for persisting completed metric buckets. Implementations:                                  |
| `InMemoryDalMetricsStore` | Built-in: zero-config in-memory store (24-hour retention by default)                           |
| `JdbcDalMetricsStore`     | Built-in: persistent JDBC store (multi-vendor: PostgreSQL, MySQL, MariaDB, Oracle, SQL Server) |
| `DalMetricsQueryService`  | SPI: read interface for querying metrics over time                                             |

### Querying

| Type                    | Purpose                                                                        |
|-------------------------|--------------------------------------------------------------------------------|
| `TelaioMetricsEndpoint` | Actuator endpoint (`telaiometrics`): HTTP and JMX interface for querying metrics |

## How Developers Use It

### Metrics Are On by Default

```java

@DalService(name = "products")
public class ProductDalService extends JpaDal<Product, Long> {
}
```

Metrics are collected automatically for all operations.

### Disable Metrics for a DAL

```java

@DalService(name = "announcements")
@DalMetrics(enabled = false)
public class AnnouncementDalService extends JpaDal<Announcement, Long> {
}
```

### Measure Only Specific Operations

```java

@DalService(name = "products")
@DalMetrics(operations = {DalOperationType.CREATE, DalOperationType.UPDATE})
public class ProductDalService extends JpaDal<Product, Long> {
}
```

Only create and update are measured. Reads are not.

### Query Metrics via the Actuator Endpoint

```bash
# Overview of all DALs (slowest operations in the last 1 hour)
curl http://localhost:8080/actuator/telaiometrics

# Metrics for a specific DAL over a custom range (DAL name is a path segment)
curl 'http://localhost:8080/actuator/telaiometrics/products?from=2026-07-02T09:00:00Z&to=2026-07-02T11:00:00Z'

# Metrics for a specific DAL + operation (both are path segments; the operation segment is case-insensitive)
curl 'http://localhost:8080/actuator/telaiometrics/products/update'
```

## Configuration

### Properties (prefix `telaio.metrics`)

| Property          | Type     | Default  | Purpose                                             |
|-------------------|----------|----------|-----------------------------------------------------|
| `enabled`         | Boolean  | `true`   | Global switch: disables metrics collection entirely |
| `bucket-duration` | Duration | 1 minute | Length of one aggregation window                    |
| `flush-interval`  | Duration | 1 minute | How often completed buckets are persisted to stores |

#### Histogram (latency percentiles)

| Property                      | Type         | Default                  | Purpose                                                   |
|-------------------------------|--------------|--------------------------|-----------------------------------------------------------|
| `histogram.first-upper-bound` | Duration     | 1 ms                     | Upper bound of the first histogram bucket                 |
| `histogram.growth-factor`     | Double       | 2.0                      | Geometric growth factor between consecutive bucket bounds |
| `histogram.bucket-count`      | Integer      | 20                       | Total number of histogram buckets                         |
| `histogram.quantiles`         | List<Double> | `[0.5, 0.9, 0.95, 0.99]` | Percentiles to compute (50th, 90th, 95th, and 99th)       |

#### In-Memory Store

| Property                | Type     | Default  | Purpose                                 |
|-------------------------|----------|----------|-----------------------------------------|
| `in-memory.retention`   | Duration | 24 hours | How long buckets are retained in memory |
| `in-memory.max-buckets` | Integer  | 10,000   | Hard cap on retained buckets            |

#### JDBC Persistence

| Property                 | Type                    | Default                 | Purpose                                                                                                           |
|--------------------------|-------------------------|-------------------------|-------------------------------------------------------------------------------------------------------------------|
| `jdbc.enabled`           | Boolean                 | `true`                  | Whether to use the JDBC store when a DataSource is available                                                      |
| `jdbc.table-name`        | String                  | `telaio_metrics_bucket` | Table name for storing metric buckets                                                                             |
| `jdbc.initialize-schema` | EMBEDDED, ALWAYS, NEVER | EMBEDDED                | Schema initialization: `EMBEDDED` (embedded databases only), `ALWAYS` (all), `NEVER` (application-managed)              |
| `jdbc.retention`         | Duration                | 7 days                  | How long persisted buckets are retained                                                                           |
| `jdbc.cleanup-interval`  | Duration                | 1 hour                  | How often expired rows are deleted                                                                                |
| `jdbc.platform`          | String                  | auto-detected           | Database platform: `postgresql`, `mysql`, `mariadb`, `oracle`, or `sqlserver`. Auto-detected from the driver when unset. |

#### Choosing the DataSource and transaction manager

The JDBC store writes on its own background thread, the flusher. The framework itself never writes inside a request or a
caller's transaction, so the store does not depend on the application's transaction management at all. Should you call
`flushNow()` from inside your own transaction, the store's statements simply take part in it. Resolution rules:

- **DataSource:** the bean marked `@TelaioMetricsDataSource` if one is present. Otherwise, the application's single (or
  `@Primary`) `DataSource`. With several DataSources and none marked or primary, the context **fails at startup** with a
  message that lists the candidates. Metrics are never persisted silently into an arbitrary database.
- **Transaction manager:** never looked up by type. The store builds a private JDBC transaction manager on the DataSource
  above. It is not registered as a bean, so Spring Boot's own `DataSource` and `TransactionManager` autoconfiguration is
  unaffected. Mark a bean `@TelaioMetricsTransactionManager` only when a different manager must drive the writes (for
  example, JTA). That manager must manage the metrics DataSource.

To keep the metrics **on a dedicated schema**, declare a DataSource whose default schema is that schema, and mark it. The
table name is deliberately unqualified, so the schema is always the connection's default. Declaring the DataSource as a
non-default candidate keeps it invisible to by-type injection, Spring Boot's DataSource autoconfiguration, and JPA. The
qualifier still resolves it:

```java

@Configuration
class MetricsStorageConfiguration {

    @Bean(defaultCandidate = false)
    @TelaioMetricsDataSource
    DataSource metricsDataSource() {
        return DataSourceBuilder.create()
            .url("jdbc:postgresql://localhost:5432/app?currentSchema=telaio_metrics")
            .username("metrics").password("...")
            .build();
    }
}
```

The recipe also works when the marked DataSource is the application's *only* one. The JDBC store's presence check
deliberately sees non-default candidates, so it does not silently fall back to the in-memory store.

#### Micrometer Export (Opt-In)

| Property                 | Type    | Default                | Purpose                                                                                                                                                    |
|--------------------------|---------|------------------------|------------------------------------------------------------------------------------------------------------------------------------------------------------|
| `micrometer.enabled`     | Boolean | `false`                | Whether to record timings to Micrometer `MeterRegistry`. Off by default; requires Micrometer on the classpath. When enabled, supersedes the in-house path. |
| `micrometer.metric-name` | String  | `telaio.dal.operation` | Micrometer metric name (tagged with `dal`, `operation`, and `outcome`)                                                                                     |

#### In-House Path Control

| Property           | Type    | Default     | Purpose                                                                                                                                                           |
|--------------------|---------|-------------|-------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| `in-house.enabled` | Boolean | null (auto) | Whether the in-house collection path is active. `null` (default) means "on unless Micrometer takes over"; `true` means "run both"; `false` means "disable in-house entirely". |

#### Actuator Endpoint

| Property                 | Type     | Default | Purpose                                        |
|--------------------------|----------|---------|------------------------------------------------|
| `endpoint.default-range` | Duration | 1 hour  | Time range when the request omits `from` or `to` |
| `endpoint.top-n`         | Integer  | 10      | Default size of the slowest-operations ranking |

### Example application.yaml

```yaml
telaio:
  metrics:
    enabled: true
    bucket-duration: 1m
    jdbc:
      enabled: true
      initialize-schema: always
      platform: postgresql
      retention: 7d
    micrometer:
      enabled: false
```

## Supported JDBC Platforms

The metrics module is tested against:

- **PostgreSQL 17**
- **MySQL 8.4**
- **MariaDB 11.4**
- **Oracle 21c**
- **SQL Server 2022**

H2 is supported for tests and development only.

## See Also

- [Observability Guide](../observability.md): metrics and audit together
- [Configuration Reference](../configuration.md): all metrics properties
- [Architecture](../architecture.md): metrics' place in interception
- [Core Module](./core.md): the DAL contract
