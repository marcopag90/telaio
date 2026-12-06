# Telaio: Mongo Module

The Mongo module is the **MongoDB backend implementation** of the persistence-agnostic DAL abstraction, built on Spring
Data MongoDB. It writes through a Spring Data Mongo repository, reads through `MongoOperations`, and converts Turkraft
filter expressions to Mongo queries.

The core contract knows nothing about MongoDB. `Dal` and `AbstractDal` use only Spring Data's paging and sorting
abstractions, and a backend implements the `execute*` SPI.

## Purpose

- **Spring Data MongoDB integration:** Writes go through your repository. Every read (list, filtered or not, and by-id)
  runs as a `Query` on `MongoOperations`. `MongoRepository` has no specification-executor analogue, and the DAL keeps
  a single read path, so the repository is never on it.
- **Filter-to-Mongo conversion:** Turkraft filter queries converted to Mongo `Query` objects (`$expr`-based)
- **Type-safe repository definitions:** Minimal boilerplate interface declarations
- **Setter-based injection:** Concrete DAL classes need no constructor in Spring
- **Metadata extraction:** Entity mapping metadata and default sort order resolution
- **Coexistence-ready:** Designed to live alongside telaio-jpa in the same application, with a dedicated, qualified
  transaction manager (see [Transactions](#transactions))

## Key Public Types

### Core DAL Implementation

| Type                       | Purpose                                                                                                                                                                                                                                                     |
|----------------------------|-------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| `MongoDal<E, I>`           | Extends `AbstractDal`, implements `MongoDalMetadata`. Writes through `MongoDalRepository`, runs every read through `MongoOperations`, and converts filters via `FilterQueryConverter`. Setter-injects `repository`, `mongoOperations`, `queryConverter`.       |
| `MongoDalRepository<E, I>` | Spring Data `@NoRepositoryBean` interface extending `MongoRepository`. Developers write `interface XRepository extends MongoDalRepository<X, String> {}`. No custom methods are needed. The DAL never reads through it, so overriding its read methods has no effect. |
| `MongoDalMetadata<E, I>`   | Read-only: `MongoDalRepository<E,I> getRepository()` and `MongoPersistentEntity<E> getPersistentEntity()`. Exposes the backing repository and Spring Data mapping metadata.                                                                                   |

### Support

| Type                            | Purpose                                                                                                                        |
|---------------------------------|--------------------------------------------------------------------------------------------------------------------------------|
| `JsonAwareFilterQueryConverter` | Primary decorator of Turkraft's `FilterQueryConverter`. It rewrites `@JsonProperty` wire names to Java names, then delegates.   |
| `EntityDefaultSortResolver`     | Resolves the default sort (ascending by id property) from Spring Data mapping metadata                                         |
| `PassThroughTransactionManager` | No-op transaction manager used as fallback on standalone Mongo. Provided by telaio-core (see [Transactions](#transactions)).  |

### Configuration

| Type                           | Purpose                                                                                                                  |
|--------------------------------|--------------------------------------------------------------------------------------------------------------------------|
| `TelaioMongoAutoConfiguration` | Spring Boot autoconfiguration (conditional on `MongoOperations` and Turkraft's `FilterQueryConverter` being on the classpath) |

## How Developers Use It

### 1. Define an Entity: use `String` ids

```java

@Document
public class Notification {

    @Id
    private String id;

    private String subject;
}
```

> **Why `String` ids:** Spring Data maps a `String` `@Id` onto `_id` (generating an ObjectId hex string when unset),
> and it round-trips cleanly through the `/dal/v1` wire contract. URLs stay plain
> (`/dal/v1/notifications/{hexId}`). `org.bson.types.ObjectId` ids are **supported as well**. telaio-mongo contributes
> the type to the framework's simple-type classification (`SimpleTypeContributor`) and registers a Jackson 3 module
> (`ObjectIdJacksonModule`), so ObjectId ids also travel as plain hex strings. `q=` filters on ObjectId fields match as
> BSON `ObjectId`s. `String` stays the recommended default. Remote clients addressing an ObjectId-backed DAL should
> declare `String` as the client-side id type (wire-identical).

### 2. Define a Repository Interface

No implementation is needed. Spring Data MongoDB generates it:

```java
public interface NotificationRepository
    extends MongoDalRepository<Notification, String> {
}
```

### 3. Define a Mongo DAL Service

Extend `MongoDal` and annotate with `@DalService`. Spring's generic-aware autowiring supplies the repository:

```java

@DalService(name = "notifications")
public class NotificationDalService extends MongoDal<Notification, String> {
}
```

The framework:

- Autowires `NotificationRepository` into the `repository` setter
- Autowires `MongoOperations` (the `MongoTemplate`) into the `mongoOperations` setter
- Autowires the primary `FilterQueryConverter` (the JSON-aware decorator of Turkraft's converter) into the `queryConverter` setter
- Autowires the `telaioMongoTransactionManager` bean into the (qualified) `transactionManager` setter
- Calls `afterPropertiesSet()` to extract the generic `<E, I>` and validate

**No constructor needed.** Setter injection keeps the class clean. Lifecycle hooks (`finalizeBeforeCreate`,
`defaultFilter()`, `defaultSort()`, and so on) work exactly as on `JpaDal`. See the
[JPA module docs](./jpa.md#4-override-lifecycle-hooks).

### 4. Use Filtering

Clients send Turkraft filter expressions in the `q` parameter, exactly as with a JPA DAL:

```bash
curl -u developer:developer 'http://localhost:8080/dal/v1/notifications?q=subject:%27URGENT%27'
```

`MongoDal` converts this to a Mongo `Query` internally. The conversion produces an **`$expr`-wrapped aggregation
expression** (that is what the Turkraft mongo artifact emits). This has two practical consequences:

- **No index use:** `$expr` predicates generally cannot use indexes (except limited equality cases), so filtered reads
  are collection scans. This is fine for moderate collections. Measure before relying on it at scale.
- **Typed literals:** Filter values are converted to the field's Java type and emitted as BSON values. Temporal
  literals (`q=createdAt>'2026-01-01T00:00:00Z'`) compare as BSON dates, identifiers compare as `ObjectId`s, and UUIDs
  compare as `UUID`s (Turkraft mongo ≥ 4.1.0).

Also note that the Mongo filter function vocabulary is thinner than JPA's. Beyond the standard operators, only `size`
and `today` are available. The upstream `mongo-language` artifact is empty.

`ObjectId`-typed fields (ids and plain fields alike) need no extra wiring. The BSON transformer converts the literal
to the field's declared type and emits a real `ObjectId`.

To replace the conversion, declare your own `FilterQueryConverter` bean and mark it `@Primary`. Turkraft's own
implementation stays in the context, and the autoconfigured decorator backs off.

## Transactions

MongoDB multi-document transactions require a **replica set** (or `mongos`). A standalone `mongod` rejects them at the
server level. That is why Spring Boot never auto-configures a `MongoTransactionManager`. Because `AbstractDal`
requires a `PlatformTransactionManager`, telaio-mongo resolves this with a **dedicated, qualified bean** named
`telaioMongoTransactionManager` (constant: `MongoDal.TRANSACTION_MANAGER_BEAN_NAME`):

- **Default (standalone-friendly):** telaio-core's no-op `PassThroughTransactionManager`. Operations run without
  transactional semantics. The delete pre-check and the removal do not share a snapshot (a TOCTOU window that the JPA
  backend does not have). A `@Version` attribute still protects delete-versus-concurrent-update. The version is part of
  the remove criteria, so a stale delete fails with `OptimisticLockingFailureException` (`409 Conflict`).
- **Opt-in full semantics:** declare a `MongoTransactionManager` bean (replica set required). The autoconfiguration
  detects it and routes it to every `MongoDal`, instead of the fallback:

  ```java
  @Bean
  MongoTransactionManager mongoTransactionManager(MongoDatabaseFactory factory) {
      return new MongoTransactionManager(factory);
  }
  ```
- **Full control:** declare your own `PlatformTransactionManager` bean *named* `telaioMongoTransactionManager`. It then
  replaces the arrangement entirely.

> **Ambiguity rule:** the opt-in detection uses "exactly one `MongoTransactionManager` bean". If you declare more
> than one (for example, in multi-database setups), the autoconfiguration cannot pick one. It falls back to the no-op
> manager and logs a WARN. Resolve this by declaring the bean you want under the `telaioMongoTransactionManager` name.

**Coexistence with telaio-jpa:** the qualified bean is registered with `defaultCandidate = false`, so it never
participates in plain by-type autowiring. `JpaDal` beans keep receiving Boot's JPA transaction manager, `MongoDal`
beans receive the Mongo one, and a mixed jpa+mongo application boots with no ambiguity.

> **Mixed applications: declare the manager under the qualified name.** In a jpa+mongo application, prefer the
> "full control" form for the opt-in as well. A *plain* `MongoTransactionManager` bean is a default-candidate
> `TransactionManager`. Spring Boot's JPA autoconfiguration creates its `JpaTransactionManager` only when no such
> bean exists (`@ConditionalOnMissingBean(TransactionManager.class)`). Without that manager, the JPA transaction
> manager would silently never be created, and the JPA DALs and repositories would bind to the Mongo one. Should you
> also declare the JPA manager yourself, the two default candidates would make every qualifier-less
> `PlatformTransactionManager` injection point ambiguous, including the JPA DALs' own setter. Declaring the bean under
> `MongoDal.TRANSACTION_MANAGER_BEAN_NAME` with `defaultCandidate = false` avoids both problems. The bean is invisible
> to Boot's condition and to by-type autowiring, and visible only to the Mongo DALs' qualified setter:
>
> ```java
> @Bean(name = MongoDal.TRANSACTION_MANAGER_BEAN_NAME, defaultCandidate = false)
> MongoTransactionManager mongoTransactionManager(MongoDatabaseFactory factory) {
>     return new MongoTransactionManager(factory);
> }
> ```
>
> This is what the showcase does (`MongoConfiguration`), with `NotificationDalService` as the live Mongo DAL next to
> the JPA ones.

## Configuration

No module-specific configuration properties. See [Configuration Reference](../configuration.md) for framework-wide
settings.

## See Also

- [Getting Started](../getting-started.md): The 3-file recipe (entity, repository, and `@DalService`)
- [JPA Module](./jpa.md): The JPA counterpart (the lifecycle hooks documented there apply here too)
- [Core Module](./core.md): `AbstractDal` base class and lifecycle hooks
- [REST API Guide](../rest-api.md): How filtering works at the HTTP boundary
- [Showcase Module](./showcase.md): `notifications`, a Mongo DAL running next to the JPA DALs on a replica set
