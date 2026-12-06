<p align="center">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="docs/assets/logo-dark.svg">
    <img src="docs/assets/logo.svg" alt="Telaio" width="360">
  </picture>
</p>

<p align="center">
  <strong>A Spring Boot framework that turns your entities into secured, audited, metered REST APIs.
  No controllers, no DTOs.</strong>
</p>

<p align="center">
  <img src="https://github.com/marcopag90/telaio/actions/workflows/ci.yml/badge.svg?branch=development" alt="CI">
  <a href="https://marcopag90.github.io/telaio/index.html"><img src="https://marcopag90.github.io/telaio/jacoco.svg" alt="Coverage"></a>
  <img src="https://img.shields.io/badge/Java-21-orange" alt="Java 21">
  <img src="https://img.shields.io/badge/Powered%20by-Spring%20Boot%204.1.2-6DB33F" alt="Powered by Spring Boot 4.1.2">
  <a href="LICENSE"><img src="https://img.shields.io/badge/License-Apache%202.0-blue" alt="License Apache 2.0"></a>
  <a href="https://central.sonatype.com/namespace/com.paganbit"><img src="https://img.shields.io/maven-central/v/com.paganbit/telaio-bom" alt="Maven Central"></a>
</p>

Telaio provides a unified **Data Access Layer (DAL)** abstraction for CRUD operations across persistence backends. The
core contract is **persistence-agnostic**. It is built on Spring Data's abstractions (`Page`, `Pageable`, `Sort`) and
knows nothing about any specific store. **JPA/Hibernate and MongoDB are the shipped backends**, with more on
the roadmap. Whatever the store, every endpoint speaks the same query language.

Declare an entity, a repository, and one small service class annotated `@DalService`, and Telaio generates a dynamic
REST endpoint for it. The endpoint comes with filtering, pagination, operation-level authorization, field-level RBAC,
structured audit logging, and performance metrics, all wired in by auto-configuration.

```java

@DalService(name = "products")
public class ProductDalService extends JpaDal<Product, Long> {
}
```

`Product` is now a full CRUD REST resource at `/dal/v1/products`: no controller, no DTO, no mapper. See
the [Quick start](#quick-start) for the complete three-file example.

## Filter anything: one query language, every backend

Every list endpoint accepts the same compact, SQL-like filter language (powered by
[**Turkraft Spring Filter**](https://github.com/turkraft/springfilter)). Every field is filterable, sortable, and
pageable out of the box, with no `findByCategoryAndPriceGreaterThan` methods, ever.

```bash
curl -u developer:developer "http://localhost:8080/dal/v1/products?q=category:'electronics'%20and%20price%3E500&sort=price,desc&page=0&size=5"
```

The expression is not tied to SQL. Telaio compiles it to whatever the store underneath speaks: the same `q=` string
becomes a JPA `Specification` on Hibernate and an `$expr` query on MongoDB. The semantics, the field-name handling,
and the RFC 9457 validation errors are the same. Swap the persistence layer and the client never notices:

```java

@DalService(name = "products")
public class ProductDalService extends JpaDal<Product, Long> {          // backed by JPA
}

@DalService(name = "notifications")
public class NotificationDalService extends MongoDal<Notification, String> {   // backed by MongoDB
}
```

Both are real classes from the showcase, running side by side in the same application. The full grammar is in the
[REST API reference](docs/rest-api.md). The same language also powers implicit server-side
[baseline filters](#server-side-filtering-baseline-filters-and-the-type-safe-builder).

## Why Telaio

Most CRUD backends repeat the same ceremony for every resource: a controller, a DTO, a mapper, a service, a repository.
Telaio collapses that into one abstraction:

- **The entity is the API.** There is no DTO layer. The entity is read, written, and returned directly. What you model
  is what the client sees, though not necessarily under your field names
  (see [No DTOs, and no lock-in to your field names](#no-dtos-and-no-lock-in-to-your-field-names)).
- **Persistence-agnostic by design.** The `Dal` contract lives in `telaio-core` and depends only on Spring Data's
  paging and sorting abstractions. A backend implements a small `execute*` SPI. JPA and MongoDB are the shipped
  implementations, not a constraint of the architecture.
- **No controllers.** A single dynamic REST controller (`/dal/v1/{dalName}`) routes every DAL by name. You never write
  `@RestController` boilerplate for a resource.
- **Pluggable field-level RBAC.** Hide or lock fields per role via a small adapter (`PropertyBasedDalRbacAdapter`) or,
  for hierarchical roles, Jackson `@JsonView`
  (`JsonViewDalRbacAdapter`).
- **Operation-level authorization.** A `DalAuthAdapter` decides, per principal and per operation, whether
  create, read, update, or delete is allowed. This is independent of RBAC's field filtering.
- **Implicit baseline filtering.** Override `defaultFilter()` and a filter is silently AND-combined with every client
  query, per principal if you like. It is enforced on reads, updates, and deletes alike. Hidden rows behave like
  missing ones. See
  [Server-side filtering](#server-side-filtering-baseline-filters-and-the-type-safe-builder).
- **Exposure control without extra code.** `@DalService(internal = true)` keeps a DAL fully functional in-process while
  hiding it from every channel. `@DalWeb(operations = {...})` exposes only a CRUD subset on REST (e.g. read-only) and
  answers everything else with `404` or `405`. `@DalWeb(operations = {})` takes the DAL off REST altogether.
- **Opt-in structured audit.** `@DalAudit` records every operation (principal, arguments, outcome, and duration) as
  logfmt or JSON Lines, under a dedicated logger category, ready for log aggregation or SIEM ingestion.
- **Metrics on by default.** Every DAL is timed per operation (counts, error rate, and latency percentiles) without any
  annotation. Store the data in memory, in a JDBC table, or forward it to Micrometer.
- **Auto-generated OpenAPI.** A concrete, per-DAL OpenAPI or Swagger document is synthesized from the entity and its
  exposure rules. No handwritten schema is needed.

## No DTOs, and no lock-in to your field names

Skipping the DTO layer is a deliberate choice, not a shortcut. The classic DTO and mapper pair duplicates every entity,
and the copies drift apart. Each new field must be declared twice and mapped once more, and every mapping is one more
place to be wrong. Telaio covers the three jobs a DTO actually does (**rename** fields for the client, **hide** fields
from the client, and **shape** a different payload per audience) declaratively, on the entity itself:

**Rename with Jackson.** `@JsonProperty` (or a global `PropertyNamingStrategy`) decouples the wire name from the Java
attribute. Telaio honors it end to end, not just in payloads (from the showcase's `Product`):

```java

@JsonProperty("cost_price")
private BigDecimal costPrice;   // the client reads and writes "cost_price"
```

The renamed field works in filter queries (`q=cost_price>100`). It is reported under its wire name in RFC 9457
validation errors, and it is documented under its wire name in the generated OpenAPI schema. `readOnly` and `writeOnly`
are derived from `@JsonProperty(access = ...)`. That also lets you add derived, wire-only fields (a `@Transient`
read-only `profit`, say) with no DTO in sight.

**Hide and shape with field-level RBAC.** Combine the renaming with a `DalRbacAdapter`, and each role receives a
different **projection** of the same entity. Elsewhere, that would cost one DTO per audience:

- `PropertyBasedDalRbacAdapter`: declare per-role readable and writable field sets using type-safe Java property
  references (`propertyName(Product::getCostPrice)`). The translation to wire names is automatic. See
  `ProductRbacAdapter` in the showcase.
- `JsonViewDalRbacAdapter`: for hierarchical roles, tier the fields with Jackson `@JsonView` and map each role to a
  view. See `EmployeeRbacAdapter` in the showcase, where `USER` ⊂ `ADMIN` ⊂
  `DEVELOPER` see progressively wider projections (renamed fields like `employeeName` included).

Both strategies are covered in depth in the [security guide](docs/security-guide.md). Filter-side renaming is in
the [REST API reference](docs/rest-api.md).

## Server-side filtering: baseline filters and the type-safe builder

The `q=` language from [Filter anything](#filter-anything-one-query-language-every-backend) also works
**server-side**. Override `defaultFilter()` in a DAL and you get an implicit **baseline
filter**. It is AND-combined with whatever the client sends and enforced on **every operation**: list reads, by-id
reads, updates, and deletes. The client cannot bypass it. An entity hidden by the filter behaves exactly like one that
does not exist. Because the filter is evaluated per request, it can depend on the authenticated principal. It is a
*visibility* filter over existing rows. It does not constrain the payload of creates, so pair it with field-level RBAC
to control what can be written. From the showcase's `ArticleDalService` (abridged):

```java

@Override
protected @Nullable FilterNode defaultFilter() {
    if (isPowerUser()) {        // role check via DalSecurityContextHelper; full code in the showcase
        return null;            // DEVELOPER/ADMIN see everything: drafts, archived, published
    }
    return ArticleFilter.where(filterBuilder)   // compile-time generated type-safe builder
        .status().equal(ArticleStatus.PUBLISHED)
        .build();               // everyone else is silently scoped to PUBLISHED articles
}
```

`ArticleFilter` is generated at compile time by Spring Filter's
[**type-safe filter builder**](https://github.com/turkraft/springfilter#type-safe-filter-builder). Annotate the entity
with `@Filterable`, and the annotation processor emits an `<Entity>Filter` class with one method per field. The compiler
therefore checks field names and operators. Both artifacts are version-managed by the Telaio BOM:

```xml
<dependency>
    <groupId>com.turkraft.springfilter</groupId>
    <artifactId>typesafe</artifactId>            <!-- runtime fluent steps -->
</dependency>
<dependency>
    <groupId>com.turkraft.springfilter</groupId>
    <artifactId>typesafe-processor</artifactId>  <!-- @Filterable + codegen -->
    <scope>provided</scope>
</dependency>
```

The processor is registered via `maven-compiler-plugin`'s `annotationProcessorPaths` (see
`telaio-showcase/pom.xml` for a working setup alongside Lombok). One caveat: the generated builders emit **Java field
names**. When a `FilterNode` is sent over the wire (e.g. `DalClient.read(FilterNode, …)`), those names must match the
JSON names, so entities with `@JsonProperty` renames need care. For one-off expressions or classes you cannot annotate,
the no-codegen alternative is `propertyName(Article::getStatus)` from telaio-introspection paired with the plain
`filterBuilder` (see the [introspection module docs](docs/modules/introspection.md)).

The full query grammar is in the [REST API reference](docs/rest-api.md). The `defaultFilter()`
hook is covered in the [core module docs](docs/modules/core.md).

## Quick start

### 1. Add the dependencies

There is no single "starter" artifact. Depend on the modules your project needs directly.

**Using a single module?** Declare it with an explicit version:

```xml

<dependency>
    <groupId>com.paganbit</groupId>
    <artifactId>telaio-core</artifactId>
    <version>2.0.1</version>
</dependency>
```

**Using several modules (the usual case)?** Import the `telaio-bom` Bill of Materials in
`dependencyManagement` once, then declare the modules without versions. At a minimum you need
`telaio-web` (REST exposure) and a persistence backend: `telaio-jpa` (Spring Data JPA) or
`telaio-mongo` (Spring Data MongoDB). For JPA, you also need a JDBC driver:

```xml

<dependencyManagement>
    <dependencies>
        <dependency>
            <groupId>com.paganbit</groupId>
            <artifactId>telaio-bom</artifactId>
            <version>2.0.1</version>
            <type>pom</type>
            <scope>import</scope>
        </dependency>
    </dependencies>
</dependencyManagement>
```

```xml

<dependencies>
    <dependency>
        <groupId>com.paganbit</groupId>
        <artifactId>telaio-web</artifactId>
    </dependency>
    <dependency>
        <groupId>com.paganbit</groupId>
        <artifactId>telaio-jpa</artifactId>
    </dependency>
    <!-- JDBC driver (PostgreSQL shown; use MySQL, MariaDB, etc. as needed) -->
    <dependency>
        <groupId>org.postgresql</groupId>
        <artifactId>postgresql</artifactId>
        <scope>runtime</scope>
    </dependency>
    <!-- Optional cross-cutting modules -->
    <dependency>
        <groupId>com.paganbit</groupId>
        <artifactId>telaio-security</artifactId>
    </dependency>
    <dependency>
        <groupId>com.paganbit</groupId>
        <artifactId>telaio-audit</artifactId>
    </dependency>
    <dependency>
        <groupId>com.paganbit</groupId>
        <artifactId>telaio-metrics</artifactId>
    </dependency>
    <dependency>
        <groupId>com.paganbit</groupId>
        <artifactId>telaio-openapi</artifactId>
    </dependency>
</dependencies>
```

The BOM manages every Telaio library module. It also aligns the third-party libraries Telaio integrates (Turkraft Spring
Filter, SpringDoc) to the versions Telaio is tested against. If you declare those directly, they can stay
version-less too. The BOM does **not** touch Spring Boot's own dependency management.

Each module autoconfigures itself (`META-INF/spring/...AutoConfiguration.imports`). No manual `@Import` or
`@ComponentScan` is needed.

### 2. Write an entity, a repository, and a `@DalService`

This is the full, real example shipped in `telaio-showcase` (`AnnouncementDalService`). It is a complete CRUD REST
resource in three small files, with no security, audit, or extra wiring:

**`Announcement.java`** (JPA entity):

```java

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "announcements")
public class Announcement {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotBlank
    @Column(nullable = false)
    private String title;

    @NotBlank
    @Column(columnDefinition = "TEXT", nullable = false)
    private String message;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private AnnouncementType type;

    @Column
    private LocalDateTime publishedAt;

    @Column
    private LocalDateTime expiresAt;
}
```

**`AnnouncementRepository.java`** (Spring Data JPA repository):

```java
public interface AnnouncementRepository extends JpaDalRepository<Announcement, Long> {
}
```

**`AnnouncementDalService.java`** (the DAL declaration):

```java

@DalService(name = "announcements")
@DalMetrics(enabled = false)
public class AnnouncementDalService extends JpaDal<Announcement, Long> {
}
```

That's it: no controller, no DTO, no mapper. `@DalMetrics(enabled = false)` is only there because this particular
example opts *out* of the metrics that are otherwise on by default. A DAL declared without `@DalSecurity` is open at the
DAL level (`PermitAll` authorization, no RBAC filtering). Authentication is still whatever your application's Spring
Security configuration requires.

### 3. Call the generated REST API

Every DAL is served under `/dal/v1/{dalName}`. Against the showcase app (HTTP Basic, user
`developer`/`developer`):

```bash
# Create
curl -u developer:developer -X POST http://localhost:8080/dal/v1/announcements \
  -H "Content-Type: application/json" \
  -d '{"title":"Maintenance window","message":"Systems will be down for maintenance.","type":"WARNING"}'

# List, filtered and paged (Turkraft Spring Filter syntax in "q")
curl -u developer:developer "http://localhost:8080/dal/v1/announcements?q=type:'WARNING'&page=0&size=10"

# Read one by id
curl -u developer:developer http://localhost:8080/dal/v1/announcements/1
```

`PATCH /dal/v1/announcements/{id}` applies a partial update. `DELETE /dal/v1/announcements/{id}` removes the entity.
Errors follow RFC 9457 (`application/problem+json`). Entities with a composite key are addressed by passing the key's
JSON as a Base64 URL-safe `{id}` segment. See [Composite IDs](docs/rest-api.md).

## Telaio-to-Telaio: the typed remote client

When two Telaio applications need to exchange data, `telaio-rest-client` gives the caller a **typed Java client** over
the other application's DAL REST API. No hand-rolled HTTP is needed, and no server-side Telaio stack lands on the
client's classpath. The module depends on the shared wire contract only. Configure the remote applications as named
connections:

```yaml
telaio:
  rest-client:
    connections:
      billing:
        base-url: https://billing.example.com
```

and call a remote DAL through a DTO mirroring the remote entity's JSON shape:

```java
record Product(Long id, String name, BigDecimal price) {
}

DalClient<Product, Long> products =
    telaioClientRegistry.get("billing").dal("products", Product.class, Long.class);

Product created = products.create(new Product(null, "Keyboard", new BigDecimal("49.90")));
DalPage<Product> page = products.read("price>10", DalPageRequest.of(0, 20));
Optional<Product> one = products.readOne(created.id());
```

Composite keys, the `q` filter language, pagination and sorting, RFC 9457 error mapping, and the merge-patch update
semantics all work exactly as they do over raw REST. The client and `telaio-web` share the same `telaio-rest-contract`
artifact, so their wire encoding cannot drift within a version. Authentication plugs in through Spring's `RestClient`
customization (see [docs/modules/rest-client.md](docs/modules/rest-client.md)).

> **Wire-compatibility policy:** the `/dal/v1` wire shape (paths, parameters, the `errors`
> problem extension, the page JSON, and the ID-encoding scheme) is **frozen**. Any change
> requires a `/dal/v2`. Applications built on different Telaio versions (1.x and 2.x alike) interoperate
> over HTTP as long as they speak `/dal/v1`.

## Architecture at a glance

The modules form two stacks that share a foundation. The **server stack** serves the DAL REST API, and the **client
stack** consumes it remotely. `telaio-rest-contract` is the hinge between the two. It codifies what both sides must
agree on. Beyond `telaio-introspection`, it is the only module they share.

### Server stack

```mermaid
graph TD
    INTRO[telaio-introspection] --> CORE[telaio-core]
    INTRO --> CONTRACT[telaio-rest-contract]
    CORE --> SEC[telaio-security]
    CORE --> AUDIT[telaio-audit]
    CORE --> METRICS[telaio-metrics]
    CORE --> WEB[telaio-web]
    CORE --> JPA[telaio-jpa]
    CORE --> MONGO[telaio-mongo]
    CONTRACT --> WEB
    WEB --> OPENAPI[telaio-openapi]
```

### Client stack

```mermaid
graph LR
    INTRO[telaio-introspection] --> CONTRACT[telaio-rest-contract]
    CONTRACT --> CLIENTSHARED[telaio-rest-client-shared]
    CLIENTSHARED --> CLIENT[telaio-rest-client]
```

The client chain is deliberately linear, with **no dependency on `telaio-core` or `telaio-web`**. Client applications
never pull in the server stack.

`telaio-introspection` is the reflection and type-utility foundation, with no DAL dependency.
`telaio-core` defines the `Dal` contract, bean registration, and the channel-agnostic interceptor SPI
(`DalInterceptorProvider`). Audit and metrics build on that SPI, so both work with core alone, over any invocation
channel, not just REST.
`telaio-security`, `telaio-audit`, `telaio-metrics`, `telaio-jpa`, and `telaio-mongo` each depend only on core.
`telaio-web` depends on core and `telaio-rest-contract`. Otherwise, these modules are independent of each other.
`telaio-openapi` builds on `telaio-web` to generate per-DAL documentation.
`telaio-jpa` and `telaio-mongo` are the backend implementations of the persistence-agnostic `Dal` contract.
Additional backends plug into the same `execute*` SPI.
`telaio-rest-contract` codifies the `/dal/v1` wire contract: the path constants, the validation-error payload, and the
composite-ID codec. It is a small artifact shared by the server and the remote client, so the two cannot drift apart.
`telaio-rest-client` is a lightweight, typed Java client for that API. It lets one Telaio application invoke another's
DALs over REST without pulling in the server-side stack. It depends on `telaio-rest-client-shared`, which brings in the wire contract, and
on `spring-boot-starter-restclient`, not on `telaio-core` or `telaio-web`. Its transport-neutral code lives in `telaio-rest-client-shared`: paging types, the exception tree, URI,
payload, and error mapping, and connection properties. The planned reactive sibling can reuse that code without pulling
in the blocking `RestClient` stack.
`telaio-showcase` is a runnable demo application that pulls in every module.

## Module map

| Module                      | Purpose                                                                   | Key type / annotation                                          | Docs                                                                    |
|-----------------------------|---------------------------------------------------------------------------|----------------------------------------------------------------|-------------------------------------------------------------------------|
| `telaio-introspection`      | Reflection and type-introspection utilities shared by other modules.      | `PropertyNameResolver`, `DefaultSimpleTypePredicate`           | [docs/modules/introspection.md](docs/modules/introspection.md)          |
| `telaio-core`               | The DAL abstraction, bean registration, and Spring Boot integration.      | `Dal<E,I>` / `AbstractDal<E,I>`, `@DalService`                 | [docs/modules/core.md](docs/modules/core.md)                            |
| `telaio-security`           | Operation-level authorization and field-level RBAC.                       | `@DalSecurity`, `DalAuthAdapter`, `DalRbacAdapter`             | [docs/modules/security.md](docs/modules/security.md)                    |
| `telaio-audit`              | Opt-in structured audit logging of DAL operations.                        | `@DalAudit`, `DalAuditEvent`, `DalAuditEventStore`             | [docs/modules/audit.md](docs/modules/audit.md)                          |
| `telaio-metrics`            | Per-DAL and per-operation usage/performance metrics, on by default.       | `@DalMetrics`, `DalMetricsAggregator`, `TelaioMetricsEndpoint` | [docs/modules/metrics.md](docs/modules/metrics.md)                      |
| `telaio-rest-contract`      | The frozen `/dal/v1` wire contract shared by server and client.           | `DalApiV1`, `DalIdCodec`, `ValidationError`                    | [docs/modules/rest-contract.md](docs/modules/rest-contract.md)          |
| `telaio-web`                | Dynamic REST exposure of every registered DAL.                            | `DalRestApiV1Controller`, `@DalId`                             | [docs/modules/web.md](docs/modules/web.md)                              |
| `telaio-openapi`            | Generates concrete, per-DAL OpenAPI/Swagger documentation.                | `DalOpenApiCustomizer`, `DalPathsGenerator`                    | [docs/modules/openapi.md](docs/modules/openapi.md)                      |
| `telaio-jpa`                | JPA/Hibernate `Dal` backend built on Spring Data JPA.                     | `JpaDal<E,I>`, `JpaDalRepository<E,I>`                         | [docs/modules/jpa.md](docs/modules/jpa.md)                              |
| `telaio-mongo`              | MongoDB `Dal` backend built on Spring Data MongoDB.                       | `MongoDal<E,I>`, `MongoDalRepository<E,I>`                     | [docs/modules/mongo.md](docs/modules/mongo.md)                          |
| `telaio-rest-client-shared` | Transport-neutral code shared by the DAL REST clients.                    | `DalPage`, `DalClientException`, `TelaioRestClientProperties`  | [docs/modules/rest-client.md](docs/modules/rest-client.md) |
| `telaio-rest-client`        | Typed (blocking) REST client to invoke another Telaio application's DALs. | `TelaioClientRegistry`, `TelaioClient`, `DalClient<E,I>`       | [docs/modules/rest-client.md](docs/modules/rest-client.md)              |
| `telaio-bom`                | Bill of Materials: import it to align all Telaio module versions.         | None                                                           | [Quick start](#quick-start)                                             |
| `telaio-showcase`           | Runnable reference application exercising every module.                   | `TelaioShowcaseApplication`                                    | [docs/modules/showcase.md](docs/modules/showcase.md)                    |
| `telaio-coverage-report`    | Build-only module aggregating JaCoCo coverage across the library modules (never published). | None                                                 | [CONTRIBUTING.md](CONTRIBUTING.md)                                      |

## Roadmap

The DAL abstraction is persistence-agnostic by design. Cross-cutting features (audit, metrics, security) already
attach to the `Dal` bean independently of the invocation channel. Planned work widens both sides of that contract:

- additional persistence backends;
- **QueryDSL** support as an alternative query technology;
- a **reactive exposure** (Spring WebFlux) as an alternative to the servlet REST boundary;
- a **reactive remote client** (`WebClient`-based sibling of `telaio-rest-client`, reusing the already-extracted
  `telaio-rest-client-shared`);
- further stores and query capabilities as the SPI matures.

## Requirements and build

- **Java 21+**: the Telaio library modules are compiled to, and distributed as, Java **21** bytecode. That is all you
  need to depend on Telaio.
- **Spring Boot 4.1.2**, **Jackson 3** (`tools.jackson.*`).

> **A note on Java 25:** `telaio-showcase` is a runnable demo (never published) and is the *only* module
> that targets Java **25**. Building or running the showcase therefore needs JDK 25+. That is a
> property of the demo app, **not** a requirement of the framework. Building the library modules on their
> own needs only JDK 21+.

```bash
mvn -pl telaio-core clean install       # build one library module (JDK 21+ is enough)
mvn clean install -DskipTests           # skip tests

mvn test                                # run all tests
mvn -pl telaio-core test                # run one module's tests

mvn -pl telaio-showcase spring-boot:run # run the demo app (needs JDK 25)
```

> A full reactor build (`mvn clean install` from the root) also compiles `telaio-showcase`, so it needs JDK 25.
> To build only the library, target the library modules (e.g. `mvn -pl telaio-core clean install`)
> or exclude the demo with `mvn clean install -pl '!telaio-showcase'`.

The showcase starts on `http://localhost:8080` with Swagger UI at `/swagger-ui.html`. It auto-starts a persistent
PostgreSQL 17 container and a single-node MongoDB 8 replica set via `spring-boot-docker-compose`. The JPA and Mongo DALs
run side by side, each with its own transaction manager. The showcase also seeds demo data idempotently. Log in with
HTTP Basic using one of the seeded test users: `developer` / `developer`, `admin` / `admin`, or `user` / `user`.

## Documentation

This README is a facade. The full developer guide lives under [`docs/`](docs/README.md):

- [Getting started](docs/getting-started.md): from an empty project to a running API.
- [Architecture](docs/architecture.md): module layering, the request adapter chain, channel-agnostic interception, and
  the DAL lifecycle.
- [REST API reference](docs/rest-api.md): endpoints, the `q` filter language, pagination, and the error model.
- [Security guide](docs/security-guide.md): authorization, RBAC strategies, and exposure control.
- [Configuration reference](docs/configuration.md): every `telaio.*` property.
- [Observability](docs/observability.md): audit log formats and metrics storage and export options.
- Per-module deep dives in the [developer guide index](docs/README.md).

## Contributing

Contributions are welcome! Telaio follows a Gitflow process. Fork from `development` with a `feature/<name>` branch
for new work, or from `main` with a `hotfix/<name>` branch for urgent fixes to the released version. Then open a pull
request. CI runs on every PR to `development` and on `hotfix/*` PRs to `main`. The full workflow (build requirements,
dev container, tests, and PR conventions) is in [`CONTRIBUTING.md`](CONTRIBUTING.md).

Found a security vulnerability? Please report it privately. See [`SECURITY.md`](SECURITY.md).

## Acknowledgments

Telaio's filter query language is powered by [**Turkraft Spring Filter**](https://github.com/turkraft/springfilter).
It is an excellent library that parses a compact `q=` expression and turns it into a JPA `Specification` or a MongoDB
`$expr` query. The expressive, type-safe filtering Telaio exposes on every read endpoint rests directly on their work.
A special thank-you to the Turkraft team and contributors for building and maintaining it.

## Commercial Support

Telaio is free and open source under the Apache License 2.0.

Commercial support is available for anyone who needs help with:

- production integration
- custom features
- migration support
- bug fixing
- security review
- architecture consulting
- long-term maintenance

For commercial support, contact: [marcopag90@gmail.com](mailto:marcopag90@gmail.com)

## Support the Project

If Telaio saves you time or is used in your company, consider sponsoring its development through
[**GitHub Sponsors**](https://github.com/sponsors/marcopag90). Sponsorship helps fund maintenance, documentation,
examples, bug fixing, and new features.

## License

Telaio is **free and open source**, licensed under the
[**Apache License, Version 2.0**](https://www.apache.org/licenses/LICENSE-2.0). You may use, modify, and distribute it,
including commercially, under the terms of the license.

See [`LICENSE`](LICENSE) for the full text.
