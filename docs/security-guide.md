# Security Guide

This guide covers Telaio's layered security model: authentication, operation-level authorization, field-level RBAC, and
exposure control.

## Security Layers

Telaio enforces security at **four distinct layers**:

```
1. Exposure (Structural)    @DalWeb(operations = {…})
                            ↓ Return 404/405, no OpenAPI

2. Authentication          Spring Security (outside Telaio)
                           ↓ Principal must be authenticated

3. Authorization (Op-level) @DalSecurity + DalAuthAdapter
                           ↓ Principal must have permission for the operation

4. RBAC (Field-level)      DalRbacAdapter
                           ↓ Request/response filtered by role
```

A request reaches each layer only if the earlier layers pass.

## The Running Example: `Product`

Every `products` example in this guide builds on one entity: the showcase's `Product`, trimmed to what matters here.
Given the entity:

```java
@Entity
public class Product {

    @Id
    @GeneratedValue
    private Long id;

    @NotBlank
    private String name;

    private String description;

    @NotNull
    private BigDecimal price;

    /** Sensitive: what the product costs us. Renamed on the wire. */
    @JsonProperty("cost_price")
    private BigDecimal costPrice;

    /** Derived from price and costPrice by the DAL hooks; absent from every writable RBAC map. */
    private BigDecimal marginPercentage;

    /** Not persisted, computed after every read/write, still serialized. */
    @Transient
    private BigDecimal profit;

    private String sku;

    /** Sensitive: internal warehouse code. Renamed on the wire. */
    @JsonProperty("internal_sku")
    private String internalSku;

    private String category;

    private Boolean available;
}
```

Three traits of this entity drive the examples that follow:

- **Sensitive fields with wire renames.** `costPrice` and `internalSku` must stay hidden from most roles. Both carry a
  `@JsonProperty` rename (`cost_price`, `internal_sku`), so the wire name and the Java name differ. The RBAC examples
  have to handle that difference.
- **Computed fields.** `marginPercentage` and `profit` are produced by the DAL, readable but never writable.
- **Roles.** The principals are the showcase's `UserRole.DEVELOPER`, `ADMIN`, and `USER` (set up in Layer 2).

## Layer 1: Exposure (Structural Boundaries)

**Purpose**: Hide operations from the API surface entirely.

**Mechanism**: `@DalWeb(operations = {…})`, the REST channel's own annotation, stacked on the `@DalService` class.
Exposure answers *from where* an operation may be called. It is declared per channel and enforced by core, once,
for every chain of that channel.

```java
@DalService(name = "articles")
@DalWeb(operations = {DalOperationType.READ, DalOperationType.READ_ONE})
public class ArticleDalService extends JpaDal<Article, Long> {
}
```

This DAL exposes **only** READ and READ_ONE (list and read-one) on REST. CREATE, UPDATE, and DELETE are not exposed.

**Behavior**:

- Calling `POST /dal/v1/articles` or `PATCH /dal/v1/articles/1` returns **405 Method Not Allowed** with an
  `Allow: GET` header and an empty body. Each URI still exposes a GET sibling: `READ` on the collection, and
  `READ_ONE` on the item.
- **404 Not Found** (empty body) is returned when the URI exposes no operation at all. One example is the item URI of an
  append-only DAL declared with `@DalWeb(operations = {CREATE, READ})`. An `internal = true` DAL, or one declared
  `@DalWeb(operations = {})`, also answers 404. It takes a different path, though. It has no chain on the REST channel,
  so the response is the same "DAL service not found" `ProblemDetail` that a nonexistent name gets. Its existence is
  not revealed either way.
- The hidden operations are **omitted from OpenAPI documentation**.
- The underlying `Dal` bean retains all methods, so trusted in-process code can still call them.

**When to use**: When the resource is **structurally read-only** for everyone, or for a specific deployment or
environment.

## Layer 2: Authentication

**Purpose**: Verify the principal's identity.

**Responsibility**: Spring Security (not Telaio).

In the showcase, `SecurityConfiguration` sets up HTTP Basic Auth with three test users:

```java
UserDetails developer = User.withUsername("developer")
    .password(encoder.encode("developer"))
    .authorities(UserRole.DEVELOPER)
    .build();

UserDetails admin = User.withUsername("admin")
    .password(encoder.encode("admin"))
    .authorities(UserRole.ADMIN)
    .build();

UserDetails user = User.withUsername("user")
    .password(encoder.encode("user"))
    .authorities(UserRole.USER)
    .build();
```

Send requests with HTTP Basic Auth:

```bash
curl -u developer:developer http://localhost:8080/dal/v1/products
```

If no valid credentials are provided, Spring Security returns **401 Unauthorized** before reaching Telaio.

## Layer 3: Authorization (Operation Level)

**Purpose**: Check if the authenticated principal can perform the requested operation.

**Mechanism**: `@DalSecurity(authAdapterClass = …)` + `DalAuthAdapter<I>`

### Defaults

- **With bare `@DalSecurity`**: Defaults to `DenyAllDalAuthAdapter`, which **denies by default** (secure). You must
  explicitly grant access.
- **Without `@DalSecurity` annotation**: Defaults to `PermitAllDalAuthAdapter`, which **permits by default** (open). No
  authorization checks run.

**This is the critical rule**: The absence of the annotation changes the default from DenyAll to PermitAll.

### DalAuthAdapter Contract

Implement `DalAuthAdapter<I>` to define who can do what:

```java
public interface DalAuthAdapter<I> {
    boolean authorizeCreate(Authentication authentication);

    boolean authorizeRead(Authentication authentication);

    boolean authorizeReadOne(Authentication authentication, I id);

    boolean authorizeUpdate(Authentication authentication, I id);

    boolean authorizeDelete(Authentication authentication, I id);
}
```

Each method returns `true` if the principal is authorized, and `false` otherwise.

### Example: Admin-Only Writes

Illustrative only. The showcase's actual `ProductAuthAdapter` is more permissive, and it also grants `DEVELOPER` write
access through a has-any-role check:

```java
@Component
public class AdminOnlyAuthAdapter implements DalAuthAdapter<Long> {

    @Override
    public boolean authorizeCreate(Authentication auth) {
        return hasRole(auth, UserRole.ADMIN);
    }

    @Override
    public boolean authorizeRead(Authentication auth) {
        return true; // Public read
    }

    @Override
    public boolean authorizeReadOne(Authentication auth, Long id) {
        return true; // Public read-one
    }

    @Override
    public boolean authorizeUpdate(Authentication auth, Long id) {
        return hasRole(auth, UserRole.ADMIN);
    }

    @Override
    public boolean authorizeDelete(Authentication auth, Long id) {
        return hasRole(auth, UserRole.ADMIN);
    }

    private boolean hasRole(Authentication auth, GrantedAuthority role) {
        return auth != null && auth.getAuthorities().contains(role);
    }
}
```

Then declare it on the DAL:

```java
@DalService(name = "products")
@DalSecurity(authAdapterClass = AdminOnlyAuthAdapter.class)
public class ProductDalService extends JpaDal<Product, Long> {
}
```

**Result**: Only ADMINs can create, update, or delete. Everyone else (even unauthenticated) can read.

### Response

If authorization fails, you get **403 Forbidden** with a generic `ProblemDetail` body. No detail is leaked, per OWASP:

```json
{
  "title": "Forbidden",
  "status": 403,
  "instance": "/dal/v1/products"
}
```

The actual denial reason goes to the application logs (DEBUG level) and, for a DAL annotated `@DalAudit` with
telaio-audit present, to a DENIED audit event. It is never exposed to the client.

## Layer 4: RBAC (Field Level)

**Purpose**: Filter request and response fields based on role.

**Mechanism**: `DalRbacAdapter<T>`

Even if a principal is authorized to CREATE a `Product`, the RBAC adapter might remove sensitive fields like
`costPrice` from the request, or hide them from the response.

### Contract

```java
public interface DalRbacAdapter<T> {
    Map<String, Object> filterInput(DalOperationType operation, Map<String, Object> input, Authentication auth);

    Object filterOutput(DalOperationType operation, T entity, Authentication auth);

    boolean canFilterOn(String fieldPath, Authentication auth);
}
```

### Filters and sorting

Hiding a field from the response is not enough. A principal who cannot see `costPrice` could still send
`q=cost_price>100` and work out its value from the rows that come back. The same principal could send
`sort=cost_price,desc&size=1` and learn which row holds the highest hidden value. `canFilterOn` closes both gaps.
Before the read runs, the `DalSecurityInterceptor` asks it about every field the caller's filter references, and about
every `sort=` key. If a field is not readable, the request is rejected with the same generic client fault as an unknown
field. A filter field gets `400 "Invalid filter expression"`, and a sort key gets `400 "Invalid sort parameter"`.
Neither parameter can therefore be used to probe which hidden properties exist.

Both built-in adapters implement the same rule: **a field is filterable and sortable exactly when it appears in the read
response**. `PropertyBasedDalRbacAdapter` checks the read readable map, and `JsonViewDalRbacAdapter` checks the active
read view. The fine print for nested paths and `Map` properties is in each adapter's Javadoc. The field path is checked
as written, by wire name or Java name, so a rename offers no bypass. Server-side default filters (`defaultFilter()`) and
the DAL's `defaultSort()` are applied inside the DAL, after this check. They are never subject to it. With `telaio-audit`
enabled, a rejected filter field or sort key that exists on the entity is recorded as a **DENIED** event, which is like
an authorization failure. Repeated probing of hidden fields is therefore visible in the audit trail, even though the
client sees only a generic 400.

The DENIED outcome is reserved for fields that **exist and are hidden**. A referenced field that does not exist on the
entity at all falls through the security check. The read's own strict validation then rejects it. The client gets the
same generic 400, but the audit records a **VALIDATION** event. On the server, the two cases stay distinguishable. A typo,
or a blind probe of a name that resolves to nothing, is a validation failure. A probe of a real hidden property is a
denied attempt. That includes a property that exists in Java but is never serialized, such as a `@JsonIgnore` field. The
audit event's `errorType` carries the fully qualified name of the exact exception (package
`com.paganbit.telaio.core.exception`): `DalFilterFieldNotReadableException` or
`DalSortFieldNotReadableException` for denied fields, and `DalInvalidFilterException` or `DalInvalidSortException` for
validation. The existence check uses the same path resolver as the read itself. That is one application-wide
`JsonPropertyPathResolver` bean, built on the application's `ObjectMapper`, so the two can never disagree. Custom `Dal`
backends must keep rejecting unknown fields in their strict filter and sort validation. An unknown field now reaches them
even on an RBAC-guarded DAL.

### Strategy 1: Property-Based RBAC

Use `PropertyBasedDalRbacAdapter` for a simple mapping from role to field set.

**From the showcase** (`ProductRbacAdapter.java`, for the `Product` entity defined at the top of this guide):

```java
@Component
public class ProductRbacAdapter extends PropertyBasedDalRbacAdapter<Product> {

    @Override
    protected Map<GrantedAuthority, Set<String>> readableFieldsByRole() {
        return Map.of(
            UserRole.DEVELOPER, Set.of(
                propertyName(Product::getId),
                propertyName(Product::getName),
                propertyName(Product::getDescription),
                propertyName(Product::getPrice),
                propertyName(Product::getCostPrice),
                propertyName(Product::getMarginPercentage),
                propertyName(Product::getProfit),
                propertyName(Product::getSku),
                propertyName(Product::getInternalSku),
                propertyName(Product::getCategory),
                propertyName(Product::getAvailable)
            ),
            UserRole.ADMIN, Set.of(
                propertyName(Product::getId),
                propertyName(Product::getName),
                propertyName(Product::getDescription),
                propertyName(Product::getPrice),
                propertyName(Product::getSku),
                propertyName(Product::getCategory),
                propertyName(Product::getAvailable)
            ),
            UserRole.USER, Set.of(
                propertyName(Product::getId),
                propertyName(Product::getName),
                propertyName(Product::getDescription),
                propertyName(Product::getPrice),
                propertyName(Product::getSku),
                propertyName(Product::getCategory),
                propertyName(Product::getAvailable)
            )
        );
    }

    @Override
    protected Map<GrantedAuthority, Set<String>> writableFieldsByRole() {
        return Map.of(
            UserRole.DEVELOPER, Set.of(
                propertyName(Product::getName),
                propertyName(Product::getDescription),
                propertyName(Product::getPrice),
                propertyName(Product::getCostPrice),
                propertyName(Product::getSku),
                propertyName(Product::getInternalSku),
                propertyName(Product::getCategory),
                propertyName(Product::getAvailable)
            ),
            UserRole.ADMIN, Set.of(
                propertyName(Product::getName),
                propertyName(Product::getDescription),
                propertyName(Product::getPrice),
                propertyName(Product::getSku),
                propertyName(Product::getCategory),
                propertyName(Product::getAvailable)
            )
        );
    }
}
```

**How it works**:

1. **On input (CREATE/UPDATE)**: The request body is filtered to include only writable fields. Unknown fields are
   dropped.
    - `DEVELOPER` can set `costPrice`. `ADMIN` cannot.
    - `USER` cannot write any field (empty set).

2. **On output (READ/READ_ONE)**: The response entity is filtered to show only readable fields.
    - `DEVELOPER` sees cost data and internal SKU.
    - `ADMIN` sees public and admin-only fields.
    - `USER` sees only public fields (for example, name, price, and availability).

**Derived fields**: Fields like `marginPercentage` are computed and only readable (not in the writable map). They appear
in responses, but a client cannot set them.

**JSON property names**: The adapter references Java property names (`Product::getCostPrice`), even though the entity
declares `@JsonProperty("cost_price")`. The framework translates to the JSON wire name automatically, so the rename is
transparent to the adapter.

### Strategy 2: JsonView-Based RBAC

Use `JsonViewDalRbacAdapter` to delegate field filtering to Jackson `@JsonView` annotations.

**From the showcase** (`EmployeeRbacAdapter.java`):

```java
@Component
public class EmployeeRbacAdapter extends JsonViewDalRbacAdapter<Employee> {

    @Override
    protected @Nullable Class<?> resolveView(DalOperationType operation, Authentication authentication) {
        if (hasRole(authentication, UserRole.DEVELOPER)) {
            return EmployeeView.Developer.class;
        }
        if (hasRole(authentication, UserRole.ADMIN)) {
            return EmployeeView.Admin.class;
        }
        if (hasRole(authentication, UserRole.USER)) {
            return EmployeeView.User.class;
        }
        return null;  // No recognized role: deny all fields
    }

    private boolean hasRole(@Nullable Authentication authentication, UserRole role) {
        return authentication != null && authentication.getAuthorities().contains(role);
    }
}
```

The `EmployeeView` class hierarchy defines which fields are visible in each view:

```java
public interface EmployeeView {
    interface User extends Department.PublicView {
    }

    interface Admin extends User {
    }

    interface Developer extends Admin {
    }
}
```

Then each field of the entity is annotated (the showcase's `Employee`, trimmed):

```java
@Entity
public class Employee {
    @Id
    @GeneratedValue
    @JsonView(EmployeeView.User.class)
    private Long id;

    @JsonView(EmployeeView.User.class)
    @JsonProperty("employeeName")
    private String fullName;

    @JsonView(EmployeeView.Admin.class)  // Only admin and developer can see
    @JsonProperty("employeeEmail")
    private String email;

    @JsonView(EmployeeView.Developer.class)  // Only developer can see
    private BigDecimal salary;
}
```

**Result**: The adapter chooses the view based on the principal's role, and Jackson filters the JSON to match.

### Choosing a Strategy

- **PropertyBased**: A simple mapping from role to field set. Easy to understand. Good for straightforward RBAC.
- **JsonView**: More expressive through Jackson annotations. Supports inheritance (User ⊂ Admin ⊂ Developer). Good for
  role hierarchies.

## Authorization vs. Exposure

**Important distinction**:

- **Authorization** (`DalAuthAdapter`): Identity-conditional. It asks, "Does this principal have permission?" The
  response is 403 if the answer is no. The operation is still documented in OpenAPI.
- **Exposure** (`@DalWeb(operations = …)`): Structural. It asks, "Is this operation published on this channel?" The
  response is 404 or 405 if it is not. The operation is omitted from OpenAPI.

**Use exposure** for:

- Resources that are read-only for everyone (structural constraint).
- Operations you want to hide entirely from the API.
- Deployment-time decisions (some deployments expose fewer operations).

**Use authorization** for:

- Identity-conditional access control.
- The operation exists, but specific principals are denied.
- Fine-grained permission checks.

## Security Configuration in Spring

Telaio integrates with Spring Security but does not replace it. You must still:

1. **Configure Spring Security** (HTTP Basic, OAuth2, LDAP, etc.).
2. **Enable authentication** (the showcase uses HTTP Basic and in-memory users).
3. **Define roles/authorities** (the showcase uses `UserRole.DEVELOPER`, `ADMIN`, and `USER`).

Example from the showcase's `SecurityConfiguration`:

```java
@Configuration
@EnableWebSecurity
public class SecurityConfiguration {

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http) {
        http
            .csrf(AbstractHttpConfigurer::disable)
            .httpBasic(Customizer.withDefaults())  // HTTP Basic Auth
            .authorizeHttpRequests(auth -> {
                auth.requestMatchers("/").permitAll();
                auth.requestMatchers("/swagger-ui/**", "/v3/api-docs/**", "/swagger-ui.html").permitAll();
                auth.requestMatchers("/actuator/**").permitAll();
                auth.anyRequest().authenticated();  // All others require auth
            });
        return http.build();
    }

    @Bean
    UserDetailsService userDetailsService(PasswordEncoder encoder) {
        // Define test users and their authorities
        return new InMemoryUserDetailsManager(developer, admin, user);
    }
}
```

Your application can use any Spring Security authentication mechanism. Telaio receives the `Authentication` object and
passes it to your adapters.

## Best Practices

1. **Start with exposure**: If a resource is structurally read-only, use `@DalWeb(operations = {READ, READ_ONE})`
   rather than denial in an adapter.

2. **Deny by default**: Use bare `@DalSecurity` (which defaults to `DenyAll`) and explicitly grant access in
   `DalAuthAdapter`. This is more secure than `PermitAll`.

3. **Combine layers**: Use exposure for structural boundaries, authorization for operation checks, and RBAC for field
   filtering.

4. **Test your adapters**: Write unit tests for your `DalAuthAdapter` and `DalRbacAdapter` to ensure the filtering is
   correct. If you write a `DalRbacAdapter` from scratch, implement `canFilterOn` too. The default accepts every field,
   which leaves hidden values open to inference through `q=` and `sort=`.

5. **Audit authorization denials**: with telaio-audit present, annotate the DAL with `@DalAudit` so that every denial is
   recorded as a DENIED event, and configure your log aggregator to flag them.

## Example: Full Security Setup

Putting the layers together for the `Product` entity defined at the top of this guide. The RBAC maps below use a reduced
field set to keep the example readable.

**Authorization adapter** (the showcase's actual `ProductAuthAdapter`: admins and developers can write;
everyone can read):

```java
@Component
public class ProductAuthAdapter implements DalAuthAdapter<Long> {

    @Override
    public boolean authorizeCreate(Authentication authentication) {
        return hasAnyRole(authentication);
    }

    @Override
    public boolean authorizeRead(Authentication authentication) {
        return true;
    }

    @Override
    public boolean authorizeReadOne(Authentication authentication, Long id) {
        return true;
    }

    @Override
    public boolean authorizeUpdate(Authentication authentication, Long id) {
        return hasAnyRole(authentication);
    }

    @Override
    public boolean authorizeDelete(Authentication authentication, Long id) {
        return hasAnyRole(authentication);
    }

    private boolean hasAnyRole(Authentication auth) {
        for (UserRole role : new UserRole[]{UserRole.ADMIN, UserRole.DEVELOPER}) {
            if (auth.getAuthorities().contains(role)) {
                return true;
            }
        }
        return false;
    }
}
```

**RBAC adapter** (developers see cost; admins and users don't; users can't write):

```java
@Component
public class ProductRbacAdapter extends PropertyBasedDalRbacAdapter<Product> {
    @Override
    protected Map<GrantedAuthority, Set<String>> readableFieldsByRole() {
        return Map.of(
            UserRole.DEVELOPER, Set.of("id", "name", "price", "costPrice", "category"),
            UserRole.ADMIN, Set.of("id", "name", "price", "category"),
            UserRole.USER, Set.of("id", "name", "price", "category")
        );
    }

    @Override
    protected Map<GrantedAuthority, Set<String>> writableFieldsByRole() {
        return Map.of(
            UserRole.DEVELOPER, Set.of("name", "price", "costPrice", "category"),
            UserRole.ADMIN, Set.of("name", "price", "category"),
            UserRole.USER, Set.of()  // Can't write
        );
    }
}
```

**DAL service**:

```java
@DalService(name = "products")
@DalSecurity(
    authAdapterClass = ProductAuthAdapter.class,
    rbacAdapterClass = ProductRbacAdapter.class
)
public class ProductDalService extends JpaDal<Product, Long> {
}
```

**Result**:

- **DEVELOPER**: Full access (all fields, can create/update/delete).
- **ADMIN**: Can read and write public fields, can't see cost.
- **USER**: Can only read public fields, can't create/update.

With telaio-audit present and the DAL annotated `@DalAudit`, every denial is recorded as a DENIED audit event.
