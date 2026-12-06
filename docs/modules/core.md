# Telaio: Core Module

The core module defines the DAL abstraction, registration, and bean lifecycle. Every library module depends on it
directly, except `telaio-introspection`, `telaio-rest-contract`, and the two REST client modules.

## Purpose

- **DAL contract:** five CRUD operations via dynamic property maps
- **Persistence-agnostic:** the contract uses only Spring Data's paging and sorting abstractions. Backends implement the
  `execute*` SPI. JPA and MongoDB are shipped, and QueryDSL support is on the roadmap.
- **Registration:** lifecycle for discovering and registering DAL beans
- **Transactions and validation:** built-in cross-cutting concerns
- **Extension hooks:** lifecycle hooks for custom business logic
- **Registry:** developer lookup of DAL beans at runtime

## Key Public Types

### Annotations

| Annotation      | Target | Purpose                                                                                                                 |
|-----------------|--------|-------------------------------------------------------------------------------------------------------------------------|
| `@DalService`   | Class  | Declares a DAL service. Attributes: `name` (required; it is also the bean name, so Spring rejects a duplicate at startup) and `internal` (default false). Which operations it exposes on a channel is declared with that channel module's annotation (`@DalWeb` in `telaio-web`). |
| `@DalOperation` | Method | Tags a method with its `DalOperationType` (used internally on `Dal` interface methods)                                  |

### Core Contracts

| Type                | Purpose                                                                                                                                                      |
|---------------------|--------------------------------------------------------------------------------------------------------------------------------------------------------------|
| `Dal<E, I>`         | CRUD contract: `E create(Map)`, `Page<E> read(FilterNode?, Pageable)`, `Optional<E> readOne(I)`, `Optional<E> update(I, Map)`, `void delete(I)`              |
| `AbstractDal<E, I>` | Base class implementing `Dal` with setter injection, lifecycle hooks, and transaction wrapping. Subclasses override `execute*()` methods and `defaultSort()` |
| `DalMetadata<E, I>` | Read-only entity type metadata (`entityClass`, `idClass`)                                                                                                    |

The maps of `create` and `update` are the payload before binding. They are keyed by JSON field name and hold values
that Jackson can convert to the declared property types: strings, booleans, numbers, lists, and maps. On REST, decimal
numbers arrive as `BigDecimal`, so no precision is lost. The DAL converts the map to the entity once, when it binds it,
so the code that reads the map (an RBAC adapter, for example) sees the payload, and the code that reads the entity sees
the declared types.

### Registration & Management

| Type                 | Purpose                                                                              |
|----------------------|--------------------------------------------------------------------------------------|
| `DalRegistry`        | Read-only interface: `getServiceByName(String)` returns `Dal<?,?>`                   |
| `DalCatalog`         | Read-only view: `DalRegistry` plus `DalDefinitionRegistry` (no registration). Adapter interceptor providers reach it through `DalAdapterContext.catalog()`. |
| `DalManager`         | Composite registry: `DalCatalog`, `DalAdapterRegistry`, and `DalRegistryWriter`. It is the single entry point for querying and registering DALs. |
| `DalDefinitionEntry` | Identity snapshot: DAL name, concrete `Dal` class, internal flag                     |
| `DalOperationType`   | Enum: `CREATE`, `READ`, `READ_ONE`, `UPDATE`, `DELETE`                               |
| `DalChannel`         | Open value type naming an invocation channel (`DalChannel.of("rest")`, `DalChannel.IN_PROCESS`). It is not an enum, so a third-party channel can plug in without touching core. |
| `DalChannelDefinition` | SPI, one bean per channel module: `channel()` and `exposedOperations(Class<?> dalClass)`. It reads the module's own annotation. |

### Lifecycle & Interception

| Type                            | Purpose                                                                                                                                                           |
|---------------------------------|-------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| `DalInterceptorProvider`        | SPI for contributing channel-agnostic interceptors (audit, metrics)                                                                                               |
| `DalInterceptionContext`        | Record carrying the `DalDefinitionEntry` (`dalName()` and `dalBeanClass()` accessors), built with `DalInterceptionContext.of(entry)`, handed to each `DalInterceptorProvider` once per DAL bean at startup |
| `DalTransactionPolicy`          | SPI for transaction management per DAL                                                                                                                            |
| `PassThroughTransactionManager` | No-op `PlatformTransactionManager` fallback for backends with no real transaction manager available                                                               |

### Operation adapter assembly

Every channel (REST today) calls a DAL through a `DalOperationAdapter` rather than through the `Dal` bean. That way,
the channel-level interceptors (exposure, denied-attempt audit, security, and field-level RBAC) always apply. Since
3.0.0, `telaio-core` assembles the chain, in package `com.paganbit.telaio.core.adapter`. It assembles one chain per
(channel, DAL). It does so for every `DalChannelDefinition` bean that a channel module registers, and for every
non-internal DAL that the definition exposes at least one operation of. Core's own `DalExposureInterceptor` enforces
exposure. It always sits outermost and takes its answer from the definition. The channel module only translates the
resulting `DalOperationNotExposedException` (on REST, into 405 with `Allow`, or 404):

| Type                            | Purpose                                                                                                                                                                                                                                              |
|---------------------------------|------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| `DelegatingDalOperationAdapter` | Base adapter backed by a `Dal`: `create`, `read`, `readOne`, `update`, and `delete` delegate to the `Dal` and return the entity directly. An empty `readOne` throws `DalEntityNotFoundException`, the same failure `AbstractDal` raises on update and delete. |
| `DalOperationAdapterAssembler`  | Runs once every singleton exists. For each channel definition and each non-internal DAL exposing something on it, it wraps the base adapter with `DalExposureInterceptor`. Then it wraps the adapter with the interceptors contributed by every `DalAdapterInterceptorProvider` bean (lowest order outermost) and publishes the proxy to the registry. Internal DALs get no adapter. |
| `DalOperationAdapterRegistry`   | Holds the assembled adapters by (channel, DAL name): `register(DalChannel, String, DalOperationAdapter)` and `get(DalChannel, String)`. `get` throws `DalNotFoundException` when the DAL has no chain on that channel: unknown, internal, or exposing nothing there. The default bean (`InMemoryDalOperationAdapterRegistry`) is registered `@ConditionalOnMissingBean`. The first registration wins. |

`DalAdapterInterceptorProvider` is the SPI that a module implements to join this chain. `telaio-audit` contributes the
denied-attempt audit, and `telaio-security` contributes authorization and RBAC. The provider receives a
`DalAdapterContext` record (`definition`, `channel`, and `catalog`, built with `DalAdapterContext.of(...)`). The same
provider is consulted once per (channel, DAL) chain, so it can read which channel it is on. To choose between the two SPIs, follow
this rule. An interceptor whose behavior depends on the channel belongs in the adapter chain. An interceptor that only
observes what happened belongs at the `Dal` level (`DalInterceptorProvider` above), which sees every channel and
in-process calls alike.

Channel modules resolve adapters from `DalOperationAdapterRegistry` under their own channel. `telaio-web` asks for
`rest` on every REST call. On REST, an empty `readOne` becomes a `404` whose `detail` is
`<Entity> was not found for id: [<id>]`. That is the same text that update and delete already return. Assembly runs in
every application that includes `telaio-core`. Without a channel module, no `DalChannelDefinition` exists and the
registry stays empty. The cost is one proxy per (channel, non-internal DAL) at startup.

### Exceptions

| Exception                            | When                                                                                                                                                              |
|--------------------------------------|-------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| `DalEntityNotFoundException`         | Entity with given ID not found                                                                                                                                    |
| `DalEntityValidationException`       | Validation fails (includes field-level details)                                                                                                                   |
| `DalDefinitionException`             | DAL misconfiguration (for example, a `Dal` bean without `@DalService`, or two `DalChannelDefinition` beans for the same channel)          |
| `DalRegistryException`               | DAL lookup fails                                                                                                                                                  |
| `DalNotFoundException`               | No DAL registered under the requested name, or no adapter for it on the requested channel. It is a subclass of `DalRegistryException` and maps to 404 on REST.   |
| `DalOperationNotExposedException`    | A call reached an operation the DAL does not expose on the chain's channel. It carries `dalName()`, `operation()`, and `channel()`. REST translates it to 405 with `Allow`, or to 404 when the URI serves nothing. |
| `DalInvalidFilterException`          | A well-formed `q=` filter the entity cannot honor: an unknown or non-persistent field, or an unknown or backend-unsupported function. Maps to 400 with `"Invalid filter expression"`. |
| `DalInvalidSortException`            | A `sort=` property the read cannot honor: unknown, non-persistent, or non-orderable. Maps to 400 with `"Invalid sort parameter"`. |
| `DalFilterFieldNotReadableException` | Subclass of `DalInvalidFilterException` raised by `telaio-security` when a `q=` field exists but the principal may not read it (same 400; audited `DENIED`)       |
| `DalSortFieldNotReadableException`   | Subclass of `DalInvalidSortException` raised by `telaio-security` when a `sort=` key exists but the principal may not read it (same 400; audited `DENIED`)        |

### Validation and JSON path resolution

Among its beans, `TelaioCoreAutoConfiguration` registers three application-wide singletons. Each one is `@ConditionalOnMissingBean`, so
an application can replace it with its own bean of the same type:

| Bean                           | Type                        | Role                                                                                                                                                                   |
|--------------------------------|-----------------------------|------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| `dalJsonPropertyPathResolver`  | `JsonPropertyPathResolver`  | Translates dot-notation property paths between Java and JSON wire names for any entity type (built on the application's `ObjectMapper`; caches per type)               |
| `dalJsonFieldNameSortRewriter` | `JsonFieldNameSortRewriter` | Rewrites caller-supplied `Sort` properties from wire names to Java names. Unknown properties raise `DalInvalidSortException`.                                           |
| `dalValidator`                 | `DalValidator`              | `validate(Object target, Class<?> type)` runs Jakarta Bean Validation over the merged entity and reports field errors under their JSON names (`DefaultDalValidator`) |

Every `AbstractDal` requires the sort rewriter and the validator (injected through `setSortRewriter` and
`setDalValidator`). `telaio-security`, `telaio-jpa`, `telaio-mongo`, and `telaio-openapi` all consume the same path
resolver. Replacing the resolver therefore changes filter and sort name resolution, RBAC field-existence checks, and
OpenAPI naming at once.

## How Developers Use It

### 1. Declare a DAL Service

Annotate a class that extends `AbstractDal` (or, more commonly, `JpaDal`) with `@DalService`:

```java

@DalService(name = "announcements")
public class AnnouncementDalService extends JpaDal<Announcement, Long> {
}
```

The framework automatically:

- Detects the `@DalService` bean (via `DalDefinitionBeanPostProcessor`) as the application context starts
- Extracts the generic type arguments `<E, I>`
- Registers it with the `DalManager` under the given name
- Wires dependencies (repository, entity manager, validator, etc.)

### 2. Expose Only Specific Operations (Optional)

Exposure is declared per channel, with the channel module's own annotation stacked on the `@DalService` class. For
REST, that is `@DalWeb` from `telaio-web`:

```java

@DalService(name = "articles")
@DalWeb(operations = {DalOperationType.READ, DalOperationType.READ_ONE})
public class ArticleDalService extends JpaDal<Article, Long> {
}
```

Articles are now read-only on REST. Core's exposure interceptor rejects create, update, and delete before they reach
the DAL. No `@DalWeb` means every operation. `@DalWeb(operations = {})` means the DAL is not on REST at all. The
`Dal` bean itself keeps every operation for in-process callers.

### 3. Make a DAL Internal (Optional)

To register a DAL with all cross-cutting features but hide it from REST and OpenAPI:

```java

@DalService(name = "app-settings", internal = true)
public class AppSettingDalService extends JpaDal<AppSetting, String> {
}
```

In-process code can still call this DAL (via `DalRegistry`). It is not exposed remotely.

### 4. Override Lifecycle Hooks (Optional)

Customize behavior through the extension hooks in `AbstractDal`:

```java

@DalService(name = "products")
public class ProductDalService extends JpaDal<Product, Long> {

    @Override
    protected void finalizeBeforeCreate(Product product) {
        // Recompute derived fields before persistence
        recomputeMargin(product);
    }

    @Override
    protected void finalizeAfterCreate(Product product) {
        // Record audit trail or side-effects after commit
        recordPrice(product, "INITIAL");
    }

    @Override
    protected @Nullable FilterNode defaultFilter() {
        // Inject a baseline filter into every read
        return null; // No default filter
    }
}
```

Available hooks:

- `finalizeBeforeCreate/Update`: modifies the entity inside the operation transaction, after validation and just before
  persistence. Changes made here are **not** re-validated.
- `finalizeAfterCreate/Update/Read/ReadOne`: side effects after the operation
- `finalizeBeforeDelete/AfterDelete(E)`: hooks around deletion (they receive the entity loaded for the delete)
- `defaultSort()`: default sort order when none is requested
- `validateSortProperty(String)`: called for every caller-supplied sort property after it has been rewritten to its
  Java name. A backend rejects properties it cannot order by with `DalInvalidSortException`. JPA and Mongo do this
  against their metamodel and mapping context. An unknown property never reaches this hook: the rewrite rejects it
  first with the same `DalInvalidSortException`.
- `defaultFilter()`: implicit filter, AND-combined with the request's `q` parameter. It applies to every operation that
  addresses existing rows: list and by-id reads, updates, and deletes. A hidden entity behaves like a missing one.
  Create payloads are not scoped by it. The returned `FilterNode` can be built type-safely with the
  `@Filterable`-generated `<Entity>Filter` builder (Spring Filter's `typesafe` and `typesafe-processor` artifacts), or
  manually through the injected `filterBuilder`. See the [introspection module docs](./introspection.md) for when to
  use which.

### 5. Validate Input Automatically

`AbstractDal` always validates input with Jakarta Bean Validation. `telaio-core` brings
`spring-boot-starter-validation`, and the `dalValidator` bean is a hard requirement of every DAL:

If `Product` has `@NotNull(message = "Price required")` on its price, a create without a price raises
`DalEntityValidationException`, which REST answers with a 400 and the field errors:

```http
POST /dal/v1/products

{ "name": "Widget" }
```

### 6. Look Up a DAL at Runtime

Inject `DalRegistry` to retrieve a DAL by name:

```java

@Service
public class MyService {
    @Autowired
    private DalRegistry dalRegistry;

    public void doSomething() {
        Dal<?, ?> dal = dalRegistry.getServiceByName("products");
        // Use the DAL directly (in-process: no channel, so all operations are available)
    }
}
```

## Configuration

No module-level configuration. Configuration lives in dependent modules (web, security, audit, metrics).

## See Also

- [JPA Module](./jpa.md): `JpaDal<E, I>` extends `AbstractDal` to delegate to Spring Data JPA
- [Security Module](./security.md): `@DalSecurity` adds authorization and RBAC on top of `@DalService`
- [Audit Module](./audit.md): `@DalAudit` adds operation logging
- [Metrics Module](./metrics.md): `@DalMetrics` adds performance monitoring
- [Web Module](./web.md): exposes DALs as REST endpoints
- [Architecture](../architecture.md): DAL lifecycle, adapter chain, and interception
- [Getting Started](../getting-started.md): the 3-file recipe
