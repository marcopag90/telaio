# Telaio: JPA Module

The JPA module is an implementation of the persistence-agnostic DAL abstraction (the other is [telaio-mongo](./mongo.md)),
built on Spring Data JPA. It delegates CRUD operations to a Spring Data JPA repository and converts Turkraft filter
expressions to JPA `Specification` objects.

The core contract knows nothing about JPA. `Dal` and `AbstractDal` use only Spring Data's paging and sorting
abstractions, and a backend implements the `execute*` SPI. MongoDB ships as `telaio-mongo`. Additional backends (for
example, QueryDSL-based querying) are on the roadmap and plug into the same contract.

## Purpose

- **Spring Data JPA integration:** Transparent delegation to your repository
- **Filter-to-JPA conversion:** Dynamic Turkraft filter queries converted to JPA `Specification`
- **Type-safe repository definitions:** Minimal boilerplate interface declarations
- **Setter-based injection:** Concrete DAL classes need no constructor in Spring
- **Metadata extraction:** Entity type and default sort order resolution

## Key Public Types

### Core DAL Implementation

| Type                     | Purpose                                                                                                                                                                                                       |
|--------------------------|---------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| `JpaDal<E, I>`           | Extends `AbstractDal`, implements `JpaDalMetadata`. Delegates CRUD to `JpaDalRepository` and converts filters to JPA `Specification`. Setter-injects `repository`, `entityManager`, `specificationConverter`. |
| `JpaDalRepository<T, I>` | Spring Data `@NoRepositoryBean` interface extending `JpaRepositoryImplementation`. Developers write `interface XRepository extends JpaDalRepository<X, Long> {}`. No custom methods are needed. Reads can be customized by overriding `findOne(Specification)` and `findAll(Specification, Pageable)` (see 3b). |
| `JpaDalMetadata<E, I>`   | Read-only: `JpaDalRepository<E,I> getRepository()` and `EntityType<E> getEntityType()`. Exposes the backing repository and JPA metamodel introspection.                                                         |

### Support

| Type                        | Purpose                                                                        |
|-----------------------------|--------------------------------------------------------------------------------|
| `EntityDefaultSortResolver` | Resolves the default sort order from the primary key of the entity             |
| `ByIdSpecification`         | Specification for filtering by ID                                              |

### Configuration

| Type                         | Purpose                                                              |
|------------------------------|----------------------------------------------------------------------|
| `TelaioJpaAutoConfiguration` | Spring Boot autoconfiguration (conditional on `DataSource` and Turkraft's `FilterSpecificationConverter` being on the classpath) |

## How Developers Use It

### 1. Define a Repository Interface

No implementation is needed. Spring Data JPA generates it:

```java
public interface AnnouncementRepository
    extends JpaDalRepository<Announcement, Long> {
}
```

Or use `@Repository` for a concrete bean:

```java
@Repository
public interface AnnouncementRepository
    extends JpaDalRepository<Announcement, Long> {
}
```

### 2. Define a JPA DAL Service

Extend `JpaDal` and annotate with `@DalService`. Spring's generic-aware autowiring supplies the repository:

```java
@DalService(name = "announcements")
public class AnnouncementDalService extends JpaDal<Announcement, Long> {
}
```

The framework:

- Autowires `AnnouncementRepository` into the `repository` setter
- Autowires `EntityManager` into the `entityManager` setter
- Autowires `FilterSpecificationConverter` into the `specificationConverter` setter
- Calls `afterPropertiesSet()` to extract the generic `<E, I>` and validate

**No constructor needed.** Setter injection keeps the class clean.

### 3. (Optional) Add Custom Methods to the Repository

If you need queries beyond CRUD:

```java
@Repository
public interface ProductRepository
    extends JpaDalRepository<Product, Long> {

    List<Product> findByPriceGreaterThan(BigDecimal price);
}
```

Then inject the typed repository into your DAL to call them:

```java
@DalService(name = "products")
public class ProductDalService extends JpaDal<Product, Long> {

    private final ProductRepository products;

    public ProductDalService(ProductRepository products) {
        this.products = products;
    }

    public List<Product> getExpensiveItems(BigDecimal threshold) {
        return products.findByPriceGreaterThan(threshold);
    }
}
```

### 3b. (Optional) Apply an Entity Graph to Reads

`JpaDal` reads through exactly two repository methods. `findOne(Specification)` serves single-entity reads (`readOne`,
the re-read at the end of `update`, and the pre-check of `delete`). `findAll(Specification, Pageable)` serves lists.
A list without a filter still goes through `findAll(Specification, Pageable)`, with `Specification.unrestricted()`.
Overriding those two methods is therefore enough to customize every read. For example, you can fetch a `LAZY`
association with a named entity graph:

```java
public interface EmployeeRepository extends JpaDalRepository<Employee, Long> {

    @EntityGraph("Employee.withDepartment")
    @Override
    Optional<Employee> findOne(Specification<Employee> spec);

    @EntityGraph("Employee.withDepartment")
    @Override
    Page<Employee> findAll(Specification<Employee> spec, Pageable pageable);
}
```

The DAL does not read through `findById`. `save` and `delete` are write paths, and none of them need an override.
An existing `findAll(Pageable)` override is no longer reached by the DAL. Move its annotations to
`findAll(Specification, Pageable)`.

### 4. Override Lifecycle Hooks

```java
@DalService(name = "products")
public class ProductDalService extends JpaDal<Product, Long> {

    @Override
    protected void finalizeBeforeCreate(Product product) {
        // Computed fields, defaults, etc.
        product.setMarginPercentage(computeMargin(product));
    }

    @Override
    protected void finalizeAfterCreate(Product product) {
        // Side-effects (e.g., write audit log, trigger event)
        recordPrice(product, "INITIAL");
    }

    @Override
    protected @Nullable FilterNode defaultFilter() {
        // Implicit row-level filter applied to every read
        return null;
    }

    @Override
    protected Sort defaultSort() {
        // Default sort when the caller doesn't specify one
        return Sort.by("id").descending();
    }
}
```

Available hooks (from `AbstractDal`):

- `finalizeBeforeCreate/Update(E)`: Modifies the entity inside the operation transaction, after validation and just
  before persistence. Changes made here are **not** re-validated.
- `finalizeAfterCreate/Update/Read/ReadOne(E)`: Side-effects after the operation
- `finalizeBeforeDelete/AfterDelete(E)`: Hooks around deletion, given the entity loaded for the delete
- `defaultSort()` returns `Sort`: Default sort order
- `defaultFilter()` returns `FilterNode?`: Implicit baseline filter, enforced on reads, updates, and deletes.
  Build the node type-safely with the `@Filterable`-generated `<Entity>Filter` builder, or manually via the
  injected `filterBuilder` (see the [introspection module docs](./introspection.md)).
  The delete pre-check runs inside the delete transaction and removes the loaded managed instance. An entity with a
  JPA `@Version` attribute is therefore race-proof: a concurrent modification results in `409 Conflict`. Without
  `@Version`, a theoretical intra-transaction window remains (known limitation).

### 5. Use Filtering

Clients send Turkraft filter expressions in the `q` parameter:

```bash
curl -u developer:developer 'http://localhost:8080/dal/v1/announcements?q=type:%27WARNING%27'
```

`JpaDal` converts this to a JPA `Specification` internally and passes it to the repository.

### 6. Validate Entities

`AbstractDal` always validates input with Jakarta Bean Validation.

```java
@Entity
public class Product {
    @NotBlank
    private String name;

    @Min(0)
    @DecimalMin("0.01")
    private BigDecimal price;
}
```

A create or update with invalid data raises `DalEntityValidationException` (a 400 HTTP response with field details).

## Example: The Product DAL

The showcase's `ProductDalService` demonstrates the full pattern:

```java
@DalService(name = "products")
@DalSecurity(
    authAdapterClass = ProductAuthAdapter.class,
    rbacAdapterClass = ProductRbacAdapter.class
)
@RequiredArgsConstructor
public class ProductDalService extends JpaDal<Product, Long> {

    private final ProductPriceHistoryRepository priceHistoryRepository;

    @Override
    protected void finalizeBeforeCreate(Product product) {
        recomputeMargin(product);
    }

    @Override
    protected void finalizeBeforeUpdate(Product product) {
        recomputeMargin(product);
    }

    @Override
    protected void finalizeAfterCreate(Product product) {
        computeProfit(product);
        recordPrice(product, "INITIAL");
    }

    @Override
    protected void finalizeAfterUpdate(Product product) {
        computeProfit(product);
        recordPrice(product, "UPDATE");
    }

    @Override
    protected void finalizeAfterRead(Product product) {
        computeProfit(product);
    }

    @Override
    protected void finalizeAfterReadOne(Product product) {
        computeProfit(product);
    }

    private void recomputeMargin(Product product) {
        BigDecimal price = product.getPrice();
        BigDecimal cost = product.getCostPrice();
        if (price.signum() > 0) {
            BigDecimal margin = price.subtract(cost)
                .divide(price, 4, RoundingMode.HALF_UP)
                .multiply(BigDecimal.valueOf(100))
                .setScale(2, RoundingMode.HALF_UP);
            product.setMarginPercentage(margin);
        }
    }

    private void computeProfit(Product product) {
        BigDecimal price = product.getPrice();
        BigDecimal cost = product.getCostPrice();
        product.setProfit(price.subtract(cost));
    }

    private void recordPrice(Product product, String reason) {
        ProductPriceHistory entry = new ProductPriceHistory(
            product.getId(),
            product.getPrice(),
            reason,
            LocalDateTime.now(ZoneId.systemDefault())
        );
        priceHistoryRepository.save(entry);
    }
}
```

## Configuration

No module-specific configuration. See [Configuration Reference](../configuration.md) for framework-wide settings.

## See Also

- [Getting Started](../getting-started.md): The 3-file recipe (entity, repository, and `@DalService`)
- [Core Module](./core.md): `AbstractDal` base class and lifecycle hooks
- [REST API Guide](../rest-api.md): How filtering works at the HTTP boundary
- [Architecture](../architecture.md): DAL lifecycle and transaction flow
