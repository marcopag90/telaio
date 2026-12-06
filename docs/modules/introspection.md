# Telaio: Introspection Module

The introspection module provides low-level reflection utilities for type classification and property name resolution.
Its only dependency is `spring-core`, and the other modules build on it.

## Purpose

The module covers three needs:

- Classifying a type as simple or complex
- Resolving property names from method references, so they survive refactoring
- Caching the resolved property names

## Key Public Types

| Type                         | Purpose                                                                                                                                                                                                                     |
|------------------------------|-----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| `DefaultSimpleTypePredicate` | Predicate that identifies simple types: `Boolean`, `Character`, `String`, `UUID`, `Optional`, and every subtype of `Number`, `Enum`, `Date`, `Temporal`, `Collection`, or `Map`, plus primitives, arrays, and enums. It accepts additional contributed types at construction. |
| `SimpleTypeContributor`      | Contribution SPI: a module exposes a bean with the extra types to classify as simple, and the framework aggregates every contribution into the shared predicate.                                                            |
| `PropertyNameResolver`       | Resolves property names from method references and caches them.                                                                                                                                                             |
| `PropertyRef`                | Serializable function to a property accessor, the argument of `PropertyNameResolver.propertyName`.                                                                                                                         |

## How Developers Use It

Telaio uses the module internally, and it is also a public utility. Its most common use is **refactor-safe property
names** in filter expressions and field lists.

You can build a filter expression without hard-coded field names in two ways:

1. **The generated type-safe builder.** Spring Filter's `typesafe` and `typesafe-processor` artifacts, both managed by
   the Telaio BOM, generate an `<Entity>Filter` class at compile time for every entity annotated with `@Filterable`.
   The compiler checks both the field names and the operators. Prefer it when you own the entity and can annotate it.
   The showcase's `ArticleDalService` uses it in its `defaultFilter()`:

   ```java
   @Override
   protected @Nullable FilterNode defaultFilter() {
       Authentication auth = DalSecurityContextHelper.getCurrentAuthentication();
       boolean isPowerUser = auth != null && auth.getAuthorities().stream()
           .anyMatch(a -> UserRole.DEVELOPER.equals(a) || UserRole.ADMIN.equals(a));
       if (isPowerUser) {
           return null;
       }
       return ArticleFilter.where(filterBuilder)
           .status().equal(ArticleStatus.PUBLISHED)
           .build();
   }
   ```

2. **`propertyName(...)` with the plain `FilterBuilder`.** No code generation: the method reference resolves the
   property name. Use it for one-off expressions, for classes you cannot annotate, or to pick fields at runtime:

   ```java
   import static com.paganbit.telaio.introspection.PropertyNameResolver.propertyName;

   filterBuilder.field(propertyName(Article::getStatus))
       .equal(filterBuilder.input(ArticleStatus.PUBLISHED))
       .get()
   ```

Both produce a `FilterNode` that carries **Java property names**. That is fine on the server, where the backends
translate them. A `FilterNode` sent through the REST client, however, needs names that match the JSON field names.

## No Configuration

The introspection module has no configuration properties.

## See Also

- [Architecture](../architecture.md): how introspection fits into the layered design
- [Core Module](./core.md): uses introspection for type resolution
- [Getting Started](../getting-started.md): method references in filters
