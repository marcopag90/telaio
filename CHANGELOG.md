# Changelog

All notable changes to this project will be documented in this file.

This project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [Unreleased]

### ⭐ New Features

- **Invocation channels.** `telaio-core` gains `DalChannel` (an open value type keyed by id, `DalChannel.of("rest")`,
  `DalChannel.IN_PROCESS`) and the `DalChannelDefinition` SPI: a channel module registers one bean that names its
  channel and answers which operations each DAL exposes on it. Core assembles **one adapter chain per
  (channel, DAL)** and enforces that answer with its own exposure interceptor, outermost in every chain; a context
  without channel modules builds no chain. A third-party channel plugs in without touching core.
- **`@DalWeb(operations = …)`** (`telaio-web`) declares what a DAL exposes on REST, stacked on the `@DalService`
  class like `@DalAudit` and `@DalMetrics`. Opt-out: absent = every operation, present = only the listed ones,
  **`operations = {}` = not on REST** (no endpoint, no OpenAPI entry, the same `404` as an unknown name).
  `@DalService(internal = true)` wins on every channel. `DalChannels.REST` is the channel id; `DalRestChannelDefinition`
  the definition bean; `DalRestOperationMapping` the one place mapping operations onto URIs and HTTP methods, shared by
  the controller contract, the `Allow` header and the OpenAPI document.

### 🐞 Bug Fixes

- **`DalRegistry.getServiceByName` throws `DalNotFoundException` for an unknown name**, like
  `getDefinitionByName` already did, instead of letting Spring's `NoSuchBeanDefinitionException` through. The
  contract is now declared on the interface.
- **`/dal/v1/{dalName}/{id}` no longer tells an internal DAL from an unknown name.** The `@DalId` resolver looked the
  DAL bean up under the client-supplied path segment, so an internal DAL answered the item routes like an exposed one
  and an unknown name surfaced as a `500`. It now resolves the DAL through its registered definition: unknown and
  internal both answer the `404` the collection route already gave, and the path segment never reaches the bean
  factory.

### ⛔ Deprecations & Removals

- **Breaking (telaio-core):** `@DalService` loses `operations`; the annotation states identity only (`name`,
  `internal`). Exposure is declared per channel by the channel module's annotation. Migration: for every
  `@DalService(name = "x", operations = {…})` write `@DalService(name = "x")` plus `@DalWeb(operations = {…})` from
  `telaio-web`; a DAL declared without `operations` needs nothing (absent `@DalWeb` = every operation, as before).
- **Breaking (telaio-core):** `DalDefinitionEntry.exposedOperations()` and the four-argument constructor are removed;
  the entry keeps `name`, `dalClass`, `internal`. The startup check "a non-internal DAL must expose at least one
  operation" is dropped (`{}` now means "not on this channel"). Migration: ask the channel's `DalChannelDefinition`
  (`exposedOperations(dalClass)`) instead of the entry.
- **Breaking (telaio-core):** `DalOperationAdapterRegistry` is keyed by channel: `register(DalChannel, String,
  DalOperationAdapter)` and `get(DalChannel, String)`. Migration: `registry.get(DalChannels.REST, name)` for the REST
  chain; a custom registry bean implements the new signatures. `DalAdapterInterceptorProvider.getInterceptor` is now
  called once per (channel, DAL) rather than once per DAL: a provider that caches per DAL name must key by channel too.
- **Breaking (telaio-core):** `DalOperationAdapter<I, E>` becomes `DalOperationAdapter<I>` with `Object` results
  (`Object create`, `Page<Object> read`, `Object readOne`, `Optional<Object> update`): the result is the entity or its
  role-filtered JSON projection, which the old `E` never was. `DelegatingDalOperationAdapter<E, I>` becomes
  `DelegatingDalOperationAdapter<I>`. `Dal<E, I>` is untouched. Migration: drop the second type argument.
- **Breaking (telaio-core):** `DalAdapterContext` becomes `record (DalDefinitionEntry definition, DalChannel channel,
  DalCatalog catalog)` and `DalInterceptionContext` becomes `record (DalDefinitionEntry definition)`; both are built
  with `of(…)`, keep `dalName()` / `dalBeanClass()` as accessors, and the adapter context exposes the new read-only
  `DalCatalog` (`DalRegistry` + `DalDefinitionRegistry`) instead of `DalManager`. `DalManager` now extends
  `DalCatalog`. Migration: `DalAdapterContext.of(entry, channel, catalog)` / `DalInterceptionContext.of(entry)` in
  tests of a custom provider; readers of `dalName()` / `dalBeanClass()` are unaffected; a provider that called
  `context.dalManager()` uses `context.catalog()` for lookups and injects what it needs to register.
- **Breaking (telaio-web):** `WebDalExposureInterceptor`, `WebDalExposureInterceptorProvider` and
  `com.paganbit.telaio.web.exception.DalOperationNotExposedException` are removed. Core raises
  `com.paganbit.telaio.core.exception.DalOperationNotExposedException(dalName, operation, channel)`; `telaio-web` only
  translates it (405 + `Allow` computed from the DAL's `@DalWeb`, or 404 with an empty body when the URI serves
  nothing — wire behavior unchanged). Migration: a consumer `@ExceptionHandler` on the web type moves to the core type.
- **Breaking (telaio-web):** `TelaioWebExceptionHandler` and `TelaioAccessDeniedExceptionHandler` are scoped to
  `DalRestApiV1Controller` (`assignableTypes`). A host application that unknowingly relied on Telaio's 400/403/404/409
  handlers for its own controllers gets Spring's defaults again (Spring Security's 401/redirect for an
  `AccessDeniedException`). Migration: add your own `@RestControllerAdvice` for your controllers.
- **Breaking (telaio-web, telaio-security):** constructor changes on `TelaioWebExceptionHandler` (now takes
  `DalDefinitionRegistry` and `DalRestChannelDefinition`), `DalIdArgumentResolver` (`DalCatalog` and
  `DalRestChannelDefinition` instead of `DalManager`), `DalOpenApiCustomizer` (gains `DalRestChannelDefinition`) and `DalSecurityInterceptorProvider` (gains a
  `DalAdapterRegistry`, since the context no longer carries `DalManager`). Migration: only code constructing these
  classes by hand (tests) is affected; the auto-configurations wire them.
- **Breaking:** the operation-adapter assembly moved from `telaio-web` to `telaio-core`, package
  `com.paganbit.telaio.core.adapter`, so every channel shares one assembler. Renamed on the way:
  `com.paganbit.telaio.web.registry.WebDalOperationAdapterRegistry` → `DalOperationAdapterRegistry`,
  `web.registry.DefaultWebDalOperationAdapterRegistry` → `InMemoryDalOperationAdapterRegistry`,
  `web.registry.WebDalOperationAdapterAssembler` → `DalOperationAdapterAssembler`,
  `com.paganbit.telaio.web.adapter.WebDalOperationAdapter` → `DelegatingDalOperationAdapter`. Methods and
  bean names (`dalOperationAdapterRegistry`, `dalOperationAdapterAssembler`) are unchanged. The assembler
  now runs in every application context that has `telaio-core`, not only in servlet web applications, so
  the adapter classes named by `@DalSecurity` must be beans in every context that has a channel module (the only
  place a chain is built). Migration: change the
  imports to `com.paganbit.telaio.core.adapter`; a custom registry bean implements the core interface and
  still replaces the default.
- **Breaking:** `com.paganbit.telaio.web.exception.DalResourceNotFoundException` is removed. An empty
  `readOne` now throws core's `DalEntityNotFoundException`, as update and delete already did, and the
  existing 404 mapping applies. Migration: catch or handle `DalEntityNotFoundException` where you caught
  the removed type.
- **Breaking** on the wire: the 404 `detail` of `GET /dal/v1/{dalName}/{id}` for a missing entity now reads
  `"<Entity> was not found for id: [<id>]"` instead of `"Resource not found with ID: <id>"`; status, title
  and media type are unchanged. Migration: a client or test that matched the old text matches the new one.

### 🔨 Dependency Upgrades

- Spring Boot 4.1.1 → 4.1.2 (parent POM).
- SpringDoc OpenAPI 3.1.0 → 3.2.0 (managed by `telaio-bom`; Scalar UI upgraded to 0.6.x, whose model
  links changed from `#model/name` to `#models/Name`).
- Lombok 1.18.46 → 1.18.48, JaCoCo 0.8.15 → 0.8.16, central-publishing-maven-plugin 0.11.0 → 0.12.0.

## [2.0.1] - 2026-09-06

### 🔄 Improvements

- **One repository override covers the whole list read on JPA.** `JpaDal` now lists through
  `findAll(Specification, Pageable)` only, passing an unrestricted specification when no filter is
  given. An `@EntityGraph` (or any other customization) on the list read is one override instead of
  two; an existing `findAll(Pageable)` override keeps compiling but is no longer used by the DAL.
  If you customized `findAll(Pageable)` (entity graph, lock, query hints), move the annotation to
  `findAll(Specification, Pageable)`.
- **One read path on Mongo too.** `MongoDal` runs every list, filtered or not, as a `Query` on
  `MongoOperations`; the repository is used for writes only. An unfiltered list no longer issues an
  unconditional count before the page is fetched. A `findAll(Pageable)` override in a
  `MongoDalRepository` keeps compiling but is no longer reached by the DAL, and repository-level
  read annotations (`@ReadPreference`, `@Meta`, `@Hint`) no longer affect DAL reads either.
  Customize reads by overriding `executeRead` or `executeReadOne` on the DAL.

## [2.0.0] - 2026-09-03

MongoDB joins JPA as a shipped backend, field-level security now also covers filtering and
sorting, and an invalid `q=` or `sort=` gives the same `400` on both backends. Validation and
field-name resolution moved to application-wide beans, which breaks a few APIs.

### ⭐ New Features

- **MongoDB backend** (`telaio-mongo`): a second `Dal` implementation, on Spring Data MongoDB,
  with the same filtering and sorting contract as JPA. It runs next to `telaio-jpa` behind one
  `/dal/v1` surface, with its own transaction manager.
- **Field-level security now covers `q=` and `sort=`.** A role that cannot read a field can no
  longer filter or sort on it, so a hidden value cannot be inferred from the rows or the order
  returned. Override `DalRbacAdapter.canFilterOn` to decide; both built-in adapters already follow
  the read permissions. A rejected field gives the same generic `400` as an unknown one.
- **Metrics can be stored in their own database.** `@TelaioMetricsDataSource` and
  `@TelaioMetricsTransactionManager` pick the DataSource, and optionally the transaction manager,
  the JDBC store writes through.

### 🐞 Bug Fixes

- **An unusable filter is a `400` on both backends.** A `q=` field the entity does not expose or
  persist, or a function the backend cannot run, used to be a `500` on JPA and a silently empty
  page on Mongo. Field names are accepted in their JSON or their Java spelling.
- **An unusable sort is a `400` on both backends**, where an unknown property used to be a `500`
  on JPA and silently ignored on Mongo. Sorting now accepts JSON field names too.
- Reading with an unpaged and unsorted `Pageable` no longer fails while applying the default sort.
- The metrics store no longer borrows the application's transaction manager. That broke startup
  when several were present, and could write metrics into the wrong database.
- Library modules build with JDK 21 again. The build required JDK 25 everywhere; it now follows
  each module's target, and only the showcase needs 25.

### ⛔ Deprecations & Removals

- **Breaking:** validation and field-name resolution are now application-wide beans, one each
  instead of one per DAL. `DalValidator` loses its type parameter, becoming
  `validate(Object target, Class<?> type)`, and `DalMapConverterValidator` is gone. Code that
  builds a DAL, a filter converter or the security interceptor by hand must pass the new beans;
  everything wired by Spring is unaffected. An `ObjectMapper` bean is now required, and
  `telaio-core` brings one.
- **Breaking:** under field-level security, a field that does not exist is a validation failure
  rather than a denied attempt. Only an existing but hidden field is audited as `DENIED`, an
  unknown one as `VALIDATION`. Clients see the same generic `400` either way.
- **Breaking:** `TypeUtil` is removed from `telaio-introspection`. Inject the
  `DefaultSimpleTypePredicate` bean instead.

### 📔 Documentation

- Showcase: a MongoDB-backed `notifications` DAL runs next to the JPA ones, demonstrating both
  backends on a single `/dal/v1` surface.

### 🔨 Dependency Upgrades

- Turkraft Spring Filter 4.0.1 → 4.1.1.

## [1.1.0] - 2026-07-29

Telaio DALs can now be consumed remotely: three new modules add a typed, blocking REST client
for the `/dal/v1` API, built on the same wire contract the server implements.

### ⭐ New Features

- Typed REST client for the DAL API (`telaio-rest-client`): `TelaioClientRegistry` hands out a
  `TelaioClient` per configured connection, and `dal(name, entityType, idType)` returns a typed
  `DalClient<E, I>` covering the full CRUD surface with paging, Spring Filter queries and sorting
  (`DalPage`, `DalPageRequest`, `DalSort`). Built on Spring's `RestClient`; it depends on neither
  `telaio-core` nor `telaio-web`, so a client application never pulls in the server modules.
- Client autoconfiguration bound to `telaio.rest-client.connections.<name>.{base-url,default-headers}`.
  Each connection inherits the application's `spring.http.client.*` settings (timeouts, SSL,
  `RestClientCustomizer` beans); per-connection authentication and headers are added with
  `TelaioRestClientCustomizer` beans. A single connection — or one named `default` — is also
  exposed as the primary `TelaioClient` bean.
- Frozen `/dal/v1` wire contract extracted into `telaio-rest-contract`, shared by server and
  client: `DalApiV1` path/parameter constants, `ValidationError`, and `DalIdCodec` — the same
  identifier encoding on both sides.
- HTTP responses are mapped to an unchecked `DalClientException` hierarchy — validation errors
  (`400` with the `errors` property), forbidden, not found, conflict, server faults, transport
  failures and "operation not exposed" (a bodiless `404`/`405`, i.e. a configuration mistake) are
  distinguishable without inspecting status codes. Reading a missing entity yields an empty
  `Optional`; mutating one throws.
- Client payloads follow RFC 7396 merge-patch semantics: a `Map` is sent as-is, so an explicit
  `null` clears a field, while `null`s in a DTO are stripped recursively and leave the stored
  value untouched.
- `telaio-rest-client-shared` holds the transport-neutral half of the client (paging types,
  exception tree, URI/payload/error mapping, configuration properties), ready to be reused by
  further transports.
- All three modules are published to Maven Central and version-managed by `telaio-bom`.

### 🔄 Improvements

- The read endpoint now returns Spring Data's `PagedModel` explicitly, so the page JSON
  (`content` + `page` metadata) is owned by Telaio. **Note:** applications that did not enable
  `@EnableSpringDataWebSupport(pageSerializationMode = VIA_DTO)` previously received the raw
  `Page` serialization (page metadata at the root) and will now see the `content` + `page` shape
  on every DAL response. Telaio no longer imposes — nor depends on — the host's page
  serialization mode.
- JaCoCo coverage reporting is part of the build: `mvn test` / `mvn verify` produce a per-module
  report under `target/site/jacoco`, and `telaio-coverage-report` aggregates every library module
  into a single report (`telaio-showcase` is excluded). CI uploads the aggregate report as a build
  artifact and publishes a coverage badge on release tags.
- `swagger-annotations-jakarta` is a regular compile dependency of `telaio-rest-contract` (its
  version aligned through `telaio-bom`), so code compiling against `ValidationError` no longer
  produces `unknown enum constant Schema$RequiredMode` warnings.
- Dependabot keeps Maven dependencies and GitHub Actions up to date.

### 🐞 Bug Fixes

- A malformed `{id}` path segment — invalid Base64 for a composite key, or a value that cannot be
  converted into the DAL's identifier type — is now rejected with `400 Bad Request` (detail
  `"Malformed resource identifier"`) instead of surfacing as a `500`.

### 📔 Documentation

- README restructured around the server and client stacks, each with a module graph; new
  `docs/modules/rest-client.md` and `docs/modules/rest-contract.md`; the configuration guide
  documents the client connection properties, and the showcase guide the DAL-to-DAL round trip it
  now performs through the client.

### ⛔ Deprecations & Removals

- **BREAKING** for 1.0.x importers: `ValidationError` moved from
  `com.paganbit.telaio.web.validation` to `com.paganbit.telaio.rest.contract.v1` (module
  `telaio-rest-contract`, which arrives transitively with `telaio-web`) and is now an immutable
  record — read it through `object()`, `field()`, `rejectValue()`, `message()` instead of the
  `getX()` getters; the no-arg constructor and setters are gone. The JSON shape is unchanged, so
  only code that imports the type needs updating.

## [1.0.1] - 2026-07-09

### ⭐ New Features

- A syntactically malformed `q` filter expression is now rejected with `400 Bad Request`
  (RFC 9457 `ProblemDetail`, detail `"Malformed filter expression"`) instead of surfacing
  as a `500`; the `400` response is documented on the read operation in the generated
  per-DAL OpenAPI (`telaio-web`, `telaio-openapi`).

### 🔨 Dependency Upgrades

- Upgrade to Turkraft Spring Filter 4.0.1 — the Spring Boot 4-compatible line of the
  filter library (previously 3.2.5, built against Spring Boot 3.5).

### 📔 Documentation

- README: Maven Central badge and 1.0.0 dependency coordinates.

## [1.0.0] - 2026-07-06

First public release, available on Maven Central under the `com.paganbit` group id.

### ⭐ New Features

- Unified, persistence-agnostic Data Access Layer (`Dal` / `AbstractDal`) with dynamic
  property-map CRUD, validation, property merging, transactional hooks and a
  `@DalService` registry (`telaio-core`, `telaio-introspection`).
- Dynamic REST API (`/dal/v1/{dalName}`) with Turkraft Spring Filter queries, Spring Data
  pagination and RFC 9457 `ProblemDetail` error responses (`telaio-web`).
- Per-DAL exposure control: `@DalService(internal = true)` hides a DAL from every remote
  boundary, `@DalService(operations = {...})` restricts the exposed CRUD operations
  (`404`/`405` at the web boundary, omitted from OpenAPI).
- CRUD-level authorization (`DalAuthAdapter`) and field-level RBAC
  (`PropertyBasedDalRbacAdapter`, `JsonViewDalRbacAdapter`) on top of Spring Security
  (`telaio-security`).
- Opt-in auditing of DAL operations with logfmt / JSON Lines output on a dedicated logger
  category, MDC correlation and granular outcomes (SUCCESS / DENIED / VALIDATION /
  NOT_FOUND / CONFLICT / ERROR) (`telaio-audit`).
- Usage and latency metrics per DAL and operation with time-bucketed aggregation,
  in-memory and multi-vendor JDBC stores (PostgreSQL, MySQL, MariaDB, Oracle, SQL Server),
  an optional Micrometer path and the `telaiometrics` actuator endpoint (`telaio-metrics`).
  Client faults (validation, not-found, conflicts) are counted separately from service
  errors (`client_error_count`).
- Concrete per-DAL OpenAPI documentation replacing the generic templated operations
  (`telaio-openapi`).
- JPA/Hibernate backend (`JpaDal`) with generic-aware setter injection and
  filter-to-`Specification` conversion (`telaio-jpa`).
- `telaio-bom` Bill of Materials aligning all library modules and integrated third
  parties.
- Concurrent modification of a `@Version`-ed entity maps to `409 Conflict`.
- GitFlow release tooling and Maven Central publishing: signed artifacts with sources and
  javadoc jars, uploaded to the Central Portal from CI on release tags.

### 🐞 Bug Fixes

- `DELETE` enforces the DAL's `defaultFilter` and runs its visibility check inside the
  delete transaction (TOCTOU hardening); deleting an entity outside the filter now
  returns `404` (previously `204`).

[unreleased]: https://github.com/marcopag90/telaio/compare/v2.0.1...HEAD
[2.0.1]: https://github.com/marcopag90/telaio/compare/v2.0.0...v2.0.1
[2.0.0]: https://github.com/marcopag90/telaio/compare/v1.1.0...v2.0.0
[1.1.0]: https://github.com/marcopag90/telaio/compare/v1.0.1...v1.1.0
[1.0.1]: https://github.com/marcopag90/telaio/compare/v1.0.0...v1.0.1
[1.0.0]: https://github.com/marcopag90/telaio/releases/tag/v1.0.0
