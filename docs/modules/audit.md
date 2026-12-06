# Telaio: Audit Module

The audit module records a durable trail of DAL operations: who performed what, when, with what arguments, and what the
outcome was. Auditing is **opt-in** through `@DalAudit`.

## Purpose

- **Operation logging:** records create, read, update, and delete events
- **Success and error tracking:** distinguishes successful, failed, and denied attempts
- **Flexible output:** TEXT (logfmt) or JSON Lines for log aggregation
- **Correlation:** optional MDC (trace ID and span ID) embedding
- **Extensible:** pluggable event store and formatter SPIs

## Key Public Types

### Annotations

| Annotation  | Target | Purpose                                                                                                                                   |
|-------------|--------|-------------------------------------------------------------------------------------------------------------------------------------------|
| `@DalAudit` | Class  | Enables auditing for a DAL. Attribute: `operations()` (default empty, which audits all operations). Omitting this annotation disables auditing. |

### Events and Storage

| Type                        | Purpose                                                                                                     |
|-----------------------------|-------------------------------------------------------------------------------------------------------------|
| `DalAuditEvent`             | Immutable snapshot: timestamp, DAL name, operation, outcome, principal, arguments, duration, and an optional error |
| `DalAuditEventStore`        | SPI: `store(DalAuditEvent)`, which returns void                                                             |
| `LoggingDalAuditEventStore` | Built-in: writes events to the configured logger category                                                   |

### Formatting

| Type                           | Purpose                                                            |
|--------------------------------|--------------------------------------------------------------------|
| `DalAuditEventFormatter`       | SPI: `format(DalAuditEvent)`, which returns `String` (single-line, thread-safe) |
| `LogfmtDalAuditEventFormatter` | Built-in: `key=value` format for human reading (TEXT)              |
| `JsonDalAuditEventFormatter`   | Built-in: JSON Lines format for machine ingestion (JSON)           |

### Support

| Type                          | Purpose                                                                                                                                                                                                                                    |
|-------------------------------|--------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| `DalAuditOutcome`             | Enum: `SUCCESS`, `VALIDATION`, `NOT_FOUND`, `CONFLICT`, `ERROR`, `DENIED`                                                                                                                                                                  |
| `DalAuditOutcomeClassifier`   | SPI: maps exceptions to outcomes. With Spring Security on the classpath, `SecurityDalAuditOutcomeClassifier` maps `AccessDeniedException` and the RBAC field rejections to `DENIED`. Those rejections are `DalFilterFieldNotReadableException` and `DalSortFieldNotReadableException`, and they are thrown only for fields that exist and are hidden. A nonexistent field is a plain VALIDATION. Everything else follows the shared `DalFailureKind` taxonomy (VALIDATION, NOT_FOUND, CONFLICT, and ERROR). Without Spring Security, `DefaultDalAuditOutcomeClassifier` applies the same taxonomy minus DENIED. |
| `DalAuditPrincipalResolver`   | SPI: `resolvePrincipal()` resolves the current principal name from context (no arguments)                                                                                                                                                 |

## How Developers Use It

### Enable Auditing on a DAL

```java
@DalService(name = "articles")
@DalAudit
public class ArticleDalService extends JpaDal<Article, Long> {
}
```

Every operation (create, read, readOne, update, and delete) is now audited.

### Audit Only Specific Operations

```java
@DalService(name = "articles")
@DalAudit(operations = {DalOperationType.READ, DalOperationType.READ_ONE})
public class ArticleDalService extends JpaDal<Article, Long> {
}
```

Only read operations are recorded. Writes are not.

### Example Audit Event

When `POST /dal/v1/articles { "title": "Hello" }` is called by user `alice`:

**TEXT format (default):**

```
timestamp=2026-07-02T10:15:30.123Z dal=articles operation=CREATE outcome=SUCCESS principal=alice durationMs=45 arg.input="{title=Hello}" mdc.spanId=def456 mdc.traceId=abc123
```

**JSON format:**

```json
{
  "timestamp": "2026-07-02T10:15:30.123Z",
  "event": "dal.audit",
  "dal": "articles",
  "operation": "CREATE",
  "outcome": "SUCCESS",
  "principal": "alice",
  "durationMs": 45,
  "args": {
    "input": "{title=Hello}"
  },
  "mdc": {
    "spanId": "def456",
    "traceId": "abc123"
  }
}
```

## Configuration

### Properties (prefix `telaio.audit`)

| Property              | Type       | Default                          | Purpose                                                                                                                       |
|-----------------------|------------|----------------------------------|-------------------------------------------------------------------------------------------------------------------------------|
| `logging.format`      | TEXT, JSON | TEXT                             | Serialization format: `TEXT` (logfmt, human) or `JSON` (JSON Lines, machine)                                                  |
| `logging.category`    | String     | `com.paganbit.telaio.audit.AUDIT` | Logger category for events. Configure a dedicated appender in `logback-spring.xml` to route auditing to a separate file or index |
| `logging.include-mdc` | Boolean    | `true`                           | Whether to copy the current MDC (trace ID and span ID) onto each event                                                        |

### Example logback-spring.xml

Route audit events to a separate file:

```xml
<appender name="AUDIT_FILE" class="ch.qos.logback.core.rolling.RollingFileAppender">
    <file>logs/audit.log</file>
    <encoder>
        <pattern>%msg%n</pattern>
    </encoder>
    <rollingPolicy class="ch.qos.logback.core.rolling.SizeAndTimeBasedRollingPolicy">
        <fileNamePattern>logs/audit.%d{yyyy-MM-dd}.%i.log</fileNamePattern>
        <maxFileSize>100MB</maxFileSize>
        <maxHistory>30</maxHistory>
    </rollingPolicy>
</appender>

<logger name="com.paganbit.telaio.audit.AUDIT" level="INFO" additivity="false">
<appender-ref ref="AUDIT_FILE"/>
</logger>
```

With `format=JSON`, use a plain `%msg%n` encoder, because the event is already JSON.

## See Also

- [Observability Guide](../observability.md): audit and metrics together
- [Configuration Reference](../configuration.md): all audit properties
- [Architecture](../architecture.md): audit's place in interception
- [Core Module](./core.md): the DAL contract
