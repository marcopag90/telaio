# Architecture Guide

This guide explains how Telaio is designed, how its modules interact, and how it processes REST requests from arrival to
response.

## Core Design Principles

**Entity as Hub**: Your JPA entity is the single source of truth. It flows through the entire request pipeline unchanged.
There is no conversion to DTOs and no shadow copy. Security adapters filter it on the way in and out, but the entity
itself remains central.

**No `@ComponentScan`**: Every Telaio autoconfiguration registers its beans explicitly, through `@Bean` methods or
`@Import` annotations. This keeps autoconfigurations self-contained, testable, and free of hidden dependencies.

**Channel-Agnostic Interception**: Concerns such as audit and metrics apply to every invocation channel (REST and
in-process calls). They do so through the core's `DalInterceptorProvider` SPI. This keeps cross-cutting logic separate
from the web boundary.

**Channel Control**: Exposure is a channel concern only. A DAL can be hidden from every channel with `internal = true`.
A DAL can also be restricted to specific operations on one channel, using that channel module's annotation
(`@DalWeb(operations = {…})` for REST). Core builds one adapter chain per (channel, DAL). It enforces the declared
exposure with a single interceptor. The underlying `Dal` bean keeps all of its methods, so trusted in-process code is
never affected.

**Shared Wire Contract**: Everything the server and the remote client must agree on to interoperate lives in
`telaio-rest-contract`. That includes the path and parameter constants, the ID encoding, and the validation-error
payload. Keeping them in one module means the two sides cannot drift apart within a contract version. The server decodes
with the same codec that the client encodes with. This gives parity by construction, and the showcase round-trip test
verifies it end to end.

**Persistence-Agnostic Core**: The `Dal` contract and `AbstractDal` depend only on Spring Data's paging and sorting
abstractions (`Page`, `Pageable`, `Sort`). The abstract `execute*` methods form the persistence SPI that a backend
implements. `telaio-jpa` and `telaio-mongo` are the shipped implementations. Additional backends, such as QueryDSL-based
querying, can plug into the same contract. They do not require changes to core, security, audit, metrics, or the web
boundary.

## Module Dependency Graph

The modules form two stacks that share a foundation. The **server stack** serves the DAL REST API, and the **client
stack** consumes it remotely. `telaio-rest-contract` is the hinge between the two. It codifies what both sides must agree
on, and beyond introspection, it is the only module they share.

### Server stack

```mermaid
graph TD
    A["telaio-introspection<br/>(reflection utilities)"]
    A --> B["telaio-core<br/>(DAL contracts)"]
    A --> R["telaio-rest-contract<br/>(/dal/v1 wire contract)"]
    B --> C["telaio-security<br/>(auth + RBAC)"]
    B --> D["telaio-audit<br/>(operation logging)"]
    B --> E["telaio-metrics<br/>(performance)"]
    B --> F["telaio-web<br/>(REST endpoints)"]
    B --> G["telaio-jpa<br/>(JPA backend)"]
    B --> M["telaio-mongo<br/>(MongoDB backend)"]
    R --> F
    F --> H["telaio-openapi<br/>(auto docs)"]
```

1. **introspection**: Type introspection and property name resolution. No Telaio dependencies.
2. **rest-contract**: The frozen `/dal/v1` wire contract. It consists of path and parameter constants (`DalApiV1`), the
   validation-error payload (`ValidationError`), and the version-agnostic ID codec (`DalIdCodec`, in the root
   package so future contract versions can reuse it). The server boundary and the remote client share it, so the wire
   shape cannot drift apart. It depends on introspection, Jackson, and swagger annotations only.
3. **core**: DAL abstraction (`Dal<E,I>`), CRUD contracts, bean registration, `DalManager`. Foundation for all modules.
4. **security**, **audit**, **metrics**: Cross-cutting adapters and interceptors. They depend on core only.
5. **web**: Dynamic REST routing (`DalRestApiV1Controller`). It depends on core and rest-contract, because it serves the
   wire shape that the contract codifies.
6. **openapi**: Auto-generates OpenAPI specs. It depends on web, because it integrates with the REST controller.
7. **jpa**: JPA/Hibernate implementation of `AbstractDal` (built on Spring Data JPA). Depends on core.
8. **mongo**: MongoDB implementation of `AbstractDal` (built on Spring Data MongoDB). Depends on core. Future
   backends plug into the same `execute*` SPI.

### Client stack

```mermaid
graph LR
    A["telaio-introspection<br/>(reflection utilities)"] --> R["telaio-rest-contract<br/>(/dal/v1 wire contract)"]
    R --> S["telaio-rest-client-shared<br/>(transport-neutral client code)"]
    S --> T["telaio-rest-client<br/>(blocking remote client)"]
```

The chain is deliberately linear. It has **no dependency on core or web**, so client applications never pull in the
server stack.

9. **rest-client-shared**: Transport-neutral client code, including paging DTOs, the `DalClientException` tree,
   URI, payload, and error mapping, and connection properties. It depends on rest-contract, Spring Web, Spring Boot
   autoconfigure, and Turkraft Spring Filter core, never on a transport, and every client transport can reuse it.
10. **rest-client**: The blocking remote client (`TelaioClientRegistry`, built on Spring's `RestClient`).

> `telaio-showcase` (the demo app) is deliberately absent from these graphs because it is not part of the architecture.
> It consumes every module above to demonstrate them, including the rest-client, which points at the app's own DAL API.

## DAL Lifecycle

When you declare a DAL service, it goes through this sequence:

```mermaid
sequenceDiagram
    participant Code as Your Code
    participant Spring as Spring Context
    participant PostProc as DalDefinitionBeanPostProcessor
    participant Manager as DalManager
    participant Assembler as DalOperationAdapterAssembler
    participant Registry as DalOperationAdapterRegistry
    participant Controller as DalRestApiV1Controller
    Code ->> Spring: @DalService public class ProductDalService extends JpaDal
    Spring ->> PostProc: Detect @DalService
    PostProc ->> Manager: Register DAL with name "products"
    Manager ->> Manager: Store definition (name, class, internal)
    Note over Assembler: At startup, per channel definition (rest: @DalWeb)
    Assembler ->> Registry: Assemble one adapter per (channel, DAL) exposing something
    Note over Controller: At request time
    Client ->> Controller: POST /dal/v1/products { name, price, ... }
    Controller ->> Registry: Lookup (rest, "products") adapter
    Registry ->> Controller: Return DalOperationAdapter
    Controller ->> Registry: Invoke adapter.create(input)
    Note over Registry: Adapter chain executes
    Registry ->> Registry: 1. DalExposureInterceptor (core: is CREATE exposed on rest?)
    Registry ->> Registry: 2. DalAuditDeniedInterceptor (record if denied)
    Registry ->> Registry: 3. DalSecurityInterceptor (authz + RBAC field filtering)
    Registry ->> Registry: 4. DelegatingDalOperationAdapter (call Dal.create)
    Registry ->> Manager: Get Dal bean
    Manager ->> Code: Dal.create(map)
    Code ->> Code: Validate input, persist
    Code ->> Registry: Return entity
    Registry ->> Controller: Return entity
    Controller ->> Client: 201 { id, name, price, ... }
```

**Key points**:

1. **Registration** happens once at startup via `DalDefinitionBeanPostProcessor` and `DalFactoryPostProcessor`. The
   operation adapters are assembled separately by `DalOperationAdapterAssembler` (in `telaio-core`). It creates one
   adapter per (channel, DAL) for every `DalChannelDefinition` bean present, and it publishes them to the
   `DalOperationAdapterRegistry`. From there, `telaio-web` resolves the `rest` chain.
2. **Exposure check** (step 1) is core's `DalExposureInterceptor`. It is parameterized with the operations that the channel
   definition declared for the DAL (`@DalWeb` on REST). A non-exposed operation raises
   `DalOperationNotExposedException`, which `telaio-web` translates into 404 or 405 before the DAL is reached.
3. **Audit denied** (step 2) records failed authorization attempts.
4. **Security** (step 3) runs the `DalAuthAdapter` to check whether the principal can perform the operation. Then it applies
   the `DalRbacAdapter`. The RBAC adapter filters input and output fields by role, and it rejects a filter that
   references a field the principal cannot read. All of this happens inside the single `DalSecurityInterceptor`. RBAC is
   not a separate interceptor in the chain.
5. **Delegation** (step 4) calls the underlying `Dal` method with the filtered input.

## Per-Request Adapter Chain (REST Channel)

When a REST request arrives at `DalRestApiV1Controller`, it flows through the `rest` **adapter chain**. Core assembles
this chain from the exposure that `telaio-web` declares through its `DalChannelDefinition`. The chain handles exposure
control, security checks, and RBAC filtering. RBAC is not a separate interceptor. The `DalSecurityInterceptor` first
checks authorization through the `DalAuthAdapter`. Then it applies the `DalRbacAdapter` to check the filter's field
references and to filter fields. The diagram shows them as distinct steps only to make the logical order visible:

```mermaid
graph TD
    A["HTTP Request<br/>POST /dal/v1/products<br/>{ name, price, costPrice }"] -->|1| B["DalExposureInterceptor<br/>(core, outermost)"]
    B -->|Check: is CREATE<br/>exposed?| C{Operation<br/>Exposed?}
    C -->|No| D["404 or 405<br/>+ Allow header"]
    C -->|Yes| E["DalAuditDeniedInterceptor"]
    D -->|Response| Z["Client"]
    E -->|Record if<br/>later denied| F["DalSecurityInterceptor"]
    F -->|Check: principal<br/>authorized?| G{Authorized?}
    G -->|No<br/>Access Denied| H["403<br/>ProblemDetail<br/>generic body"]
    H -->|Response| Z
    G -->|Yes| I["DalRbacAdapter<br/>(field filtering, applied by<br/>DalSecurityInterceptor)"]
    I -->|Filter input<br/>by role| J["DelegatingDalOperationAdapter<br/>(calls Dal method)"]
    J -->|Invoke<br/>Dal.create input| K["Dal Bean"]
    K -->|Business logic:<br/>validate, merge,<br/>persist| L["Entity"]
    J -->|Filter output<br/>by role| M["Filtered Entity"]
    M -->|Response| Z
```

**Exit points (errors return `ProblemDetail`):**

- **404 / 405** (Exposure): Operation not on the exposed list. 405 includes `Allow: POST,GET,…` header; 404 with an
  empty body if the URI exposes no operation. A DAL declared `@DalWeb(operations = {})` or `internal = true` has
  no chain on REST and answers the unknown-name `ProblemDetail` 404 instead.
- **403** (Security): `DalAuthAdapter` denied the principal. Body is generic (no detail leaks per OWASP).
- **400** (Validation): Entity validation failed. Body includes field-level `errors` extension.
- **404** (Not Found): Entity with the given ID doesn't exist.
- **409** (Conflict): A `@Version`-ed entity was modified concurrently between load and save or removal. Generic body.
- **500** (Server Error): Unexpected exception. Logged but never leaked to the client.

**Success path**:

- After the chain, the filtered entity is returned to the client (201 for CREATE, 200 or 204 for UPDATE, and so on).

## Channel-Agnostic Dal Interception

Independent of the adapter chain, the core `DalInterceptionBeanPostProcessor` wraps every `Dal` bean with interceptors from
`DalInterceptorProvider` beans. This path applies to **all channels** (REST and in-process calls):

```mermaid
graph TD
    A["Invocation Channel<br/>(REST or<br/>in-process call)"] -->|Any channel| B["DalInterceptorProvider Chain"]
    B -->|1. AUDIT_PRECEDENCE<br/>outermost| C["DalAuditInterceptor"]
    C -->|Record START| D["Invoke next"]
    D -->|2. METRICS_PRECEDENCE<br/>= AUDIT + 1000| E["DalMetricsInterceptor"]
    E -->|Time the op| F["Invoke next"]
    F -->|Call the actual| G["Dal Method<br/>create/read/update/etc"]
    G -->|Outcome| H["Audit records<br/>SUCCESS / client faults<br/>(VALIDATION, NOT_FOUND, CONFLICT) / ERROR"]
    H -->|Metrics recorded| I["Result returned<br/>to caller"]
```

**Key insight**: Audit and metrics work with `telaio-core` alone, independent of the REST module. If you call a `Dal`
bean directly from business logic, audit and metrics still apply.

**Precedence**:

- `AUDIT_PRECEDENCE`: Outermost. Sees and records every invocation.
- `METRICS_PRECEDENCE = AUDIT_PRECEDENCE + 1000`: Just inside audit. Times the actual operation.

## Validation and Transaction Flow

When a REST request reaches the `Dal` bean, the following happens:

```mermaid
graph TD
    A["DelegatingDalOperationAdapter<br/>receives input Map"] -->|1: UPDATE only| B["Fetch existing entity<br/>(executeReadOne), then<br/>DalPropertyMerger"]
    B -->|Merge partial<br/>patch into<br/>fetched entity| C["Entity with<br/>merged values"]
    C -->|2| D["DalValidator<br/>(Bean Validation)"]
    D -->|Validate against<br/>@NotNull, @NotBlank,<br/>etc. constraints| E{Valid?}
    E -->|No| F["DalEntityValidationException<br/>→ 400"]
    E -->|Yes| G["DalTransactionPolicy<br/>(transactional)"]
    G -->|Wrap in<br/>Spring transaction| H["TransactionTemplate.execute()<br/>inside AbstractDal"]
    H -->|Call business<br/>logic override<br/>if present| I["executeCreate()/<br/>executeUpdate()"]
    I -->|Persist to DB| J["JPA repository"]
    J -->|COMMIT on success<br/>ROLLBACK on error| K["Entity in DB"]
    K -->|Return to<br/>adapter chain| L["Response"]
```

**Transactional boundaries**:

- Each DAL operation runs in a `TransactionTemplate` whose `TransactionDefinition` comes from `DalTransactionPolicy`.
- Validation happens before the transaction, so invalid input fails fast with a 400.
- Persistence happens inside the transaction.
- The transaction is committed before the response is returned to the client.

**Custom logic**:

You can override the `finalize*` hooks (`finalizeBeforeCreate`, `finalizeAfterCreate`, `finalizeBeforeUpdate`,
`finalizeAfterUpdate`, `finalizeAfterRead`, `finalizeAfterReadOne`) on `AbstractDal`. Use them to add business rules,
side effects, or enrichment. The `executeCreate()` and `executeRead()` methods are abstract persistence operations
implemented by `JpaDal`, not customization hooks.

## Security Model

Telaio employs a **layered security model** with four distinct concerns:

```mermaid
graph TD
    A["HTTP Request<br/>+ Principal"] -->|1| B["@DalSecurity(authAdapterClass)"]
    B -->|Defaults:<br/>Bare @DalSecurity → DenyAll<br/>Absent → PermitAll| C["DalAuthAdapter<br/>(operation-level)"]
    C -->|Check: Can principal<br/>create/read/update/delete?| D{Authorized?}
    D -->|No| E["403 Access Denied<br/>generic body"]
    E -->|Response| Z["Client"]
    D -->|Yes| F["DalRbacAdapter<br/>(field-level)"]
    F -->|Input: Filter fields<br/>the principal<br/>can write| G["Filtered Input"]
    G -->|Process| H["Entity in DB"]
    H -->|Output: Filter fields<br/>the principal<br/>can read| I["Filtered Entity"]
    I -->|Response| Z
    J["Structural Exposure<br/>@DalWeb operations={…}"] -->|vs| K["Conditional Authorization<br/>DalAuthAdapter"]
    J -->|Hides operations<br/>from API<br/>404/405<br/>no OpenAPI| L["Read-only<br/>or<br/>structural restriction"]
    K -->|Denies operations<br/>per principal<br/>403 in logs<br/>stays in OpenAPI| M["Identity-conditional<br/>authorization"]
```

**Four layers** (in order of checking):

1. **Exposure**: `@DalWeb(operations = {…})`. If the operation is not in the list, Telaio returns 404 or 405
   immediately. This is structural: the operation never exists for anyone on that channel.
2. **Authentication**: Spring Security principals must be authenticated (handled by `SecurityConfiguration` in the
   showcase).
3. **Operation-Level Authorization** (`DalAuthAdapter`): Does the authenticated principal have permission for this
   operation? Defaults to `DenyAll` (bare `@DalSecurity`) or `PermitAll` (no annotation).
4. **Field-Level Access Control** (`DalRbacAdapter`): Which fields can the principal read and write? Applies after
   authorization passes.

**Defaults**:

- **With `@DalSecurity`** (bare): `DenyAllDalAuthAdapter` and `NoopDalRbacAdapter`, so the DAL is **secure by default**.
  You must explicitly grant access.
- **Without `@DalSecurity`**: `PermitAllDalAuthAdapter` and `NoopDalRbacAdapter`, so the DAL is **open by default**.
  This is useful for public APIs.

## Configuration and Autoregistration

Telaio uses **explicit `@Bean` registration** in autoconfigurations, never `@ComponentScan`. This pattern keeps modules
self-contained and testable:

```mermaid
graph LR
    A["telaio-core<br/>TelaioCoreAutoConfiguration"] -->|Registers| B["DalManager<br/>DalOperationAdapterRegistry<br/>DalOperationAdapterAssembler<br/>DalPropertyMerger<br/>DalTransactionPolicy<br/>TelaioVersionProvider"]
    C["telaio-security<br/>TelaioSecurityAutoConfiguration"] -->|Registers| D["DalSecurityInterceptorProvider<br/>(creates DalSecurityInterceptor)"]
    E["telaio-audit<br/>TelaioAuditAutoConfiguration"] -->|Registers| F["DalAuditInterceptorProvider<br/>DalAuditEventStore"]
    G["telaio-metrics<br/>TelaioMetricsAutoConfiguration"] -->|Registers| H["DalMetricsInterceptorProvider<br/>DalMetricsStore<br/>DalMetricsFlushScheduler"]
    I["telaio-web<br/>TelaioWebAutoConfiguration"] -->|Registers via @Import / @Bean| J["DalRestApiV1Controller<br/>DalRestChannelDefinition"]
    K["telaio-openapi<br/>TelaioOpenApiAutoConfiguration"] -->|Registers| L["DalOpenApiCustomizer<br/>DalPathsGenerator"]
```

**Why explicit registration?**

- **Testability**: Autoconfigurations can be tested with `ApplicationContextRunner` without
  `BeanDefinitionOverrideException`.
- **Clarity**: Every bean and its dependencies are explicit in the code, not hidden by classpath scanning.
- **Modularity**: Modules can be included or excluded cleanly. No transitive scan side effects.

## Error Handling

All errors are mapped to RFC 9457 `ProblemDetail` with `application/problem+json` content type:

```mermaid
graph TD
    A["Exception thrown<br/>in DAL or adapter"] -->|Caught by| B["TelaioWebExceptionHandler<br/>(Spring @ExceptionHandler)"]
    B -->|Categorize| C{Error Type}
    C -->|400<br/>Validation| D["DalEntityValidationException"]
    D -->|Response| E["ProblemDetail<br/>status: 400<br/>detail: Validation failed<br/>errors: field-level array"]
    C -->|403<br/>Access Denied| F["AccessDeniedException<br/>(Spring Security)"]
    F -->|Mapped by| G["TelaioAccessDeniedExceptionHandler"]
    G -->|Response| H["ProblemDetail<br/>status: 403<br/>title: Forbidden<br/>detail: (omitted)"]
    C -->|404<br/>Not Found| I["DalEntityNotFoundException<br/>DalNotFoundException"]
    I -->|Response| J["ProblemDetail<br/>status: 404"]
    C -->|409<br/>Conflict| P["OptimisticLockingFailureException<br/>(@Version race)"]
    P -->|Response| Q["ProblemDetail<br/>status: 409<br/>detail: generic"]
    C -->|500<br/>Server Error| K["DalRegistryException"]
    K -->|Log at WARN| L["ProblemDetail<br/>status: 500<br/>detail: generic<br/>logged internally"]
    M["Logging Policy"] -->|4xx, 403| N["DEBUG<br/>(client errors,<br/>don't flood logs)"]
    M -->|5xx| O["WARN with stack<br/>(server fault)"]
    E -->|Response| Z["Client"]
    H -->|Response| Z
    J -->|Response| Z
    L -->|Response| Z
```

**Logging policy**: 4xx errors are logged at DEBUG to avoid flooding production logs. The durable trail is
**telaio-audit**, where DENIED and ERROR events are always recorded. The handler maps `DalRegistryException` to a generic
500. Other unexpected exceptions fall back to Spring's default error handling.

## Request Flow: Complete Example

Here is a complete walkthrough of a PATCH request to update a product:

```
1. Client sends:
   PATCH /dal/v1/products/1
   Authorization: Basic ZGV2ZWxvcGVyOmRldmVsb3Blcg==
   Content-Type: application/json
   { "price": 1299.99 }

2. DalRestApiV1Controller receives the request
   ↓

3. DalOperationAdapter.update() is called (the chain assembled by telaio-core)
   ↓

4. DalExposureInterceptor (core) checks: Is UPDATE in @DalWeb(operations = {…})?
   If not → DalOperationNotExposedException, translated by telaio-web to 405 + Allow or 404 (both empty body)
   If yes → continue
   ↓

5. DalAuditDeniedInterceptor: standby (will record if later denied)
   ↓

6. DalSecurityInterceptor checks: Does principal "developer" have UPDATE authorization?
   If DalAuthAdapter.authorizeUpdate(auth, id) returns false → 403 + audit DENIED
   If true → continue
   ↓

7. DalSecurityInterceptor applies the DalRbacAdapter to the input:
   - Input is { "price": 1299.99 }
   - DEVELOPER role can write: name, price, etc.
   - Result: same (all fields are writable)
   ↓

8. DelegatingDalOperationAdapter delegates to Dal.update(id, filteredInput)
   ↓

9. AbstractDal fetches the existing entity via executeReadOne(id),
   then DalPropertyMerger merges the patch into it:
   Product { id: 1, name: "Laptop", price: 999.99, … }
   + { "price": 1299.99 }
   = Product { id: 1, name: "Laptop", price: 1299.99, … }
   ↓

10. DalValidator: Check Bean Validation constraints. If @NotNull price and it's set → pass
    ↓

11. DalTransactionPolicy: Open transaction
    ↓

12. AbstractDal.executeUpdate(): Delegate to repository.save(entity)
    ↓

13. Hibernate: UPDATE products SET … (UPDATE statement)
    ↓

14. Transaction commits
    ↓

15. DalSecurityInterceptor applies the DalRbacAdapter to the output:
    - Output is the updated Product
    - DEVELOPER can read all fields
    - Result: same
    ↓

16. DalMetricsInterceptor records the timing (metrics are on by default).
    The showcase "products" DAL is annotated @DalAudit, so DalAuditInterceptor
    also records:
    SUCCESS, operation=UPDATE, principal=developer, durationMs=45
    ↓

17. Controller returns: 200 { id: 1, name: "Laptop", price: 1299.99, … }
```

## Summary

Telaio separates concerns across layers:

- **Core** (`telaio-core`): DAL abstraction, registration, CRUD contracts.
- **Wire contract** (`telaio-rest-contract`): The frozen `/dal/v1` shape: constants, ID codec, and validation-error
  payload, shared by server and client.
- **REST channel** (`telaio-web`): REST routing, the `@DalWeb` declaration of exposed operations (its
  `DalChannelDefinition`), and the translation of core's rejections into 404/405 responses. The exposure check
  itself runs in core.
- **Remote client** (`telaio-rest-client-shared`, `telaio-rest-client`): A typed client of the DAL REST API, built on
  the same wire contract the server serves.
- **Cross-cutting** (`telaio-security`, `telaio-audit`, `telaio-metrics`): Interceptors and adapters plugged into both
  layers.
- **Persistence** (`telaio-jpa`): JPA-specific implementation.
- **Documentation** (`telaio-openapi`): Auto-generated specs.

This modular design lets you use Telaio in different contexts (REST and in-process calls) while keeping concerns
isolated and composable.
