# Telaio: Security Module

The security module provides operation-level authorization and field-level RBAC (role-based access control) for DAL
operations. It requires Spring Security on the classpath.

## Purpose

- **Operation-level authorization:** `DalAuthAdapter` defines CRUD-level access rules
- **Field-level RBAC:** `DalRbacAdapter` filters input and output properties by role
- **Integration with Spring Security:** works with `Authentication` and `GrantedAuthority`
- **Pluggable adapters:** built-in strategies for common patterns

## Key Public Types

### Annotations

| Annotation     | Target | Purpose                                                                                                                                                                                                                                   |
|----------------|--------|-------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| `@DalSecurity` | Class  | Configures the auth and RBAC adapters for a DAL. Attributes: `authAdapterClass` and `rbacAdapterClass`. Default: `@DalSecurity(DenyAllDalAuthAdapter, NoopDalRbacAdapter)`. **Omitting this annotation entirely gives PermitAll and Noop (open).** |

### Authorization (Operation-Level)

| Type                      | Purpose                                                                                                                                                       |
|---------------------------|---------------------------------------------------------------------------------------------------------------------------------------------------------------|
| `DalAuthAdapter<I>`       | SPI: `boolean authorizeCreate/Read(Authentication)` and `boolean authorizeReadOne/Update/Delete(Authentication, I id)`. Return `true` to allow, or `false` to deny. |
| `PermitAllDalAuthAdapter` | Built-in: allows every operation. Authentication is enforced upstream by Spring Security.                                                                    |
| `DenyAllDalAuthAdapter`   | Built-in: denies all users for all operations (the default when `@DalSecurity` is present)                                                                    |

### RBAC (Field-Level)

| Type                          | Purpose                                                                                                                                                                                                                                                                                                     |
|-------------------------------|-------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| `DalRbacAdapter<T>`           | SPI: `Map<String,Object> filterInput(DalOperationType, Map<String,Object>, Authentication)`, `Object filterOutput(DalOperationType, T, Authentication)`, and `boolean canFilterOn(String fieldPath, Authentication)`. `canFilterOn` asks whether the principal may reference this field in a `q=` filter or as a `sort=` key. All methods are `default` pass-through. A rejected field that does not exist on the entity falls through to the read's own validation (audit VALIDATION, not DENIED). |
| `NoopDalRbacAdapter`          | Built-in: no filtering (the default, with or without `@DalSecurity`)                                                                                                                                                                                                                                      |
| `PropertyBasedDalRbacAdapter` | Built-in: abstract base class that defines readable and writable fields per role through property name maps                                                                                                                                                                                                 |
| `JsonViewDalRbacAdapter`      | Built-in: abstract base class that delegates to Jackson `@JsonView` annotations on the entity                                                                                                                                                                                                               |

### Support

| Type                       | Purpose                                                                                                            |
|----------------------------|--------------------------------------------------------------------------------------------------------------------|
| `DalSecurityContextHelper` | Utility: `getCurrentAuthentication()` and `getCurrentRequestAttributes()`                                          |
| `DalAccessDeniedException` | Exception raised when authorization fails. It maps to a 403 HTTP response with a generic body; `DalAccessDeniedMessageResolver` sets the message that is logged and audited. |

## How Developers Use It

### Default Behavior

**No `@DalSecurity` annotation:**

```java

@DalService(name = "announcements")
public class AnnouncementDalService extends JpaDal<Announcement, Long> {
}
```

This gives **PermitAll auth and Noop RBAC**. Every operation is allowed, and no field is hidden. Authentication is
whatever your Spring Security configuration enforces.

**Bare `@DalSecurity` annotation:**

```java

@DalService(name = "bulletins")
@DalSecurity
public class BulletinDalService extends JpaDal<Bulletin, Long> {
}
```

This gives **DenyAll auth and Noop RBAC**. All operations are denied (403) unless a custom auth adapter is supplied.

### Strategy 1: Operation-Level Authorization

Implement `DalAuthAdapter` to control which operations each role can perform:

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

Then wire it:

```java

@DalService(name = "products")
@DalSecurity(authAdapterClass = ProductAuthAdapter.class)
public class ProductDalService extends JpaDal<Product, Long> {
}
```

### Strategy 2: Field-Level RBAC via Property Maps

Extend `PropertyBasedDalRbacAdapter` to define readable and writable fields per role. The readable map also decides which
fields a `q=` filter may reference and which keys a `sort=` may order by. A field pruned from the response is rejected
as a filter criterion or sort key, with the same 400 as an unknown field. That holds whether the caller spells it by its
wire name or its Java name. A referenced field that does not exist on the entity at all is not a denial. It falls
through to the read's own strict validation (audited `VALIDATION`, same generic 400).

A grant on a nested object covers only the children granted with it. A granted property of a `Map`, `Object`, or JSON
tree type is returned whole, since its content has no declared properties to grant, and every path below it can be
filtered on.

```java

@Component
public class ProductRbacAdapter extends PropertyBasedDalRbacAdapter<Product> {

    @Override
    protected Map<GrantedAuthority, Set<String>> readableFieldsByRole() {
        return Map.ofEntries(
            Map.entry(new SimpleGrantedAuthority("USER"),
                Set.of("id", "name", "price", "description")),
            Map.entry(new SimpleGrantedAuthority("DEVELOPER"),
                Set.of("id", "name", "price", "costPrice", "description", "internalSku", "marginPercentage")),
            Map.entry(new SimpleGrantedAuthority("ADMIN"),
                Set.of("id", "name", "price", "costPrice", "description", "internalSku", "marginPercentage"))
        );
    }

    @Override
    protected Map<GrantedAuthority, Set<String>> writableFieldsByRole() {
        return Map.ofEntries(
            Map.entry(new SimpleGrantedAuthority("DEVELOPER"),
                Set.of("name", "price", "costPrice", "description", "internalSku")),
            Map.entry(new SimpleGrantedAuthority("ADMIN"),
                Set.of("name", "price", "costPrice", "description", "internalSku"))
        );
    }
}
```

Wire it:

```java

@DalService(name = "products")
@DalSecurity(
    authAdapterClass = ProductAuthAdapter.class,
    rbacAdapterClass = ProductRbacAdapter.class
)
public class ProductDalService extends JpaDal<Product, Long> {
}
```

When a USER requests `PATCH /dal/v1/products/1`, `ProductAuthAdapter.authorizeUpdate()` denies it with a 403, because
only ADMIN and DEVELOPER may write. When the same USER reads the product, `ProductRbacAdapter.filterOutput()` removes
`costPrice`, `internalSku`, and `marginPercentage`, which a USER cannot read.

### Strategy 3: Field-Level RBAC via Jackson `@JsonView`

Use `@JsonView` annotations on the entity for hierarchical role-based visibility. The read view also governs the `q=`
filter and the `sort=` keys. Only properties visible in the view may be referenced, and a property with no `@JsonView`
is never filterable. A property the entity does not declare at all falls through to the read's own validation instead:

```java
public interface EmployeeView {
    interface User extends Department.PublicView {}
    interface Admin extends User {}
    interface Developer extends Admin {}
}

@Entity
public class Employee {
    @Id
    @JsonView(EmployeeView.User.class)
    private Long id;

    @JsonProperty("employeeName")
    @JsonView(EmployeeView.User.class)
    private String name;

    @JsonProperty("employeeEmail")
    @JsonView(EmployeeView.User.class)
    private String email;

    @JsonView(EmployeeView.Admin.class)
    private BigDecimal salary;

    @JsonView(EmployeeView.Developer.class)
    private String internalNotes;
}
```

Extend `JsonViewDalRbacAdapter` to map roles to views:

```java

@Component
public class EmployeeRbacAdapter extends JsonViewDalRbacAdapter<Employee> {

    @Override
    protected @Nullable Class<?> resolveView(DalOperationType operation, Authentication auth) {
        if (auth == null) return null; // Deny all

        Set<String> roles = auth.getAuthorities().stream()
            .map(GrantedAuthority::getAuthority)
            .collect(Collectors.toSet());

        if (roles.contains("DEVELOPER")) return EmployeeView.Developer.class;
        if (roles.contains("ADMIN")) return EmployeeView.Admin.class;
        if (roles.contains("USER")) return EmployeeView.User.class;
        return null; // Unknown role → deny
    }
}
```

Wire it:

```java

@DalService(name = "employees")
@DalSecurity(
    authAdapterClass = PermitAllDalAuthAdapter.class,
    rbacAdapterClass = EmployeeRbacAdapter.class
)
public class EmployeeDalService extends JpaDal<Employee, Long> {
}
```

Now responses include only the fields visible to the principal's role. The view hierarchy automatically includes the
parent fields.

## Configuration

No module-specific configuration. See also the [Security Guide](../security-guide.md) for detailed strategy examples.

## See Also

- [Security Guide](../security-guide.md): deep dive into authorization patterns
- [REST API Guide](../rest-api.md): how 403 errors are returned
- [Architecture](../architecture.md): security's place in the adapter chain
- [Core Module](./core.md): the DAL contract
