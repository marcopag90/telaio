# Telaio: REST Contract Module

The rest-contract module codifies the **wire contract of the DAL REST API v1** (`/dal/v1`) as a tiny, dependency-light
artifact. The server boundary (`telaio-web`) and the remote client (`telaio-rest-client`) share it. Whatever both sides
must agree on to interoperate lives here, so the two sides cannot drift apart within a version.

## Purpose

- Single source of truth for the `/dal/v1` **path and parameter constants** (including the `errors` ProblemDetail
  extension property name).
- The **ID path-segment codec** (`DalIdCodec`): simple IDs travel raw, and composite IDs travel as URL-safe unpadded
  Base64 of their JSON. `telaio-web` decodes with it, and `telaio-rest-client` encodes with it, so parity holds by
  construction.
- The **validation-error payload** (`ValidationError`): the server serializes it on `400 Bad Request`, and the client
  deserializes it.

## Key Public Types

| Type                 | Purpose                                                                                      |
|----------------------|----------------------------------------------------------------------------------------------|
| `DalApiV1`           | Constants: `BASE_PATH` (`/dal/v1`), `q`, `page`, `size`, and `sort` parameter names, and the `errors` property |
| `DalIdCodec`         | `encode(id, idType)` and `decode(rawId, idType)` for the `{id}` path segment                  |
| `DalIdCodecException`| Neutral failure raised by the codec. Each side wraps it in its own boundary exception.       |
| `ValidationError`    | One field-level validation failure: `{object, field, rejectValue, message}`. `object` and `field` are always present. `rejectValue` and `message` are optional. |

### Package layout

The artifact is split into two layers, so that a future `v2` can coexist without disturbing v1:

- **`com.paganbit.telaio.rest.contract`**: the version-agnostic root, for contract types that are not tied to one
  contract version. Today it holds `DalIdCodec` and `DalIdCodecException`. The codec is a general encoding technique
  that future contract versions or other transports can reuse. Its behavior stays frozen while v1 binds to it (see the
  compatibility policy below).
- **`com.paganbit.telaio.rest.contract.v1`**: the types that define the `/dal/v1` wire shape, namely `DalApiV1` and
  `ValidationError`.

The simple-versus-composite classification is delegated to telaio-introspection's `DefaultSimpleTypePredicate`. It
evaluates the **declared** ID type. That is the same input the server derives from `Dal#getIdClass()`, and the typed
client receives it as `Class<ID>`. On the server, the framework aggregates every `SimpleTypeContributor` bean into the
predicate, so a persistence backend can classify its identifier type as simple. A `DalIdCodec` built without an
explicit predicate uses the default classification.

> **Note on paging parameter names:** `page`, `size`, and `sort` are Spring Data's *default* web parameter names.
> Server applications must not customize them (`spring.data.web.pageable.*` or `spring.data.web.sort.*`). Doing so
> breaks the frozen v1 contract for every remote client.

## Compatibility policy

The v1 wire shape is **frozen**. That covers the paths, the parameters, the `errors` extension, the page JSON, the
ID-encoding scheme, and the simple-type classification. Any change is a breaking API change. It requires a new contract
version (`/dal/v2`, in a new `v2` package in this artifact), never an in-place edit.

This freeze extends to `DalIdCodec`, even though the codec lives in the version-agnostic root. While v1 binds to it, a
contract version (or any other use) that needs a different encoding introduces a **new codec**. It never changes this
one in place. A failing client/server round-trip test is a server regression by default.

The page JSON (Spring Data's `PagedModel` shape) is owned by Spring Data. If a Spring Data upgrade ever changes it, the
**server compensates** with custom serialization. Deployed clients never have to follow.

The client module mirrors this convention on its side (`client.blocking.v1.DalClient`, frozen with the wire). It is
designed so that v1 and a future v2 coexist on the same connection. See
[Versioning & coexistence](./rest-client.md#versioning--coexistence).

## Dependencies

The module depends on `telaio-introspection` (whose only compile dependency is `spring-core`), Jackson 3
(`jackson-databind` and `jackson-annotations`), and swagger annotations. jSpecify arrives transitively.

The swagger dependency is a regular compile dependency. The contract DTOs carry runtime-retained `@Schema` annotations
in their bytecode, so consumers need the annotation classes on the compile classpath to build without warnings. The jar
contains annotations only and pulls in no runtime behavior. The annotations are used only when springdoc is present on
the server.

Applications need not declare the swagger dependency themselves. It arrives transitively from any Telaio module that
depends on the contract.

## No Configuration

The rest-contract module has no configuration properties.

## See Also

- [Client Module](./rest-client.md): the typed remote client built on this contract
- [Web Module](./web.md): the server boundary serving `/dal/v1`
- [REST API reference](../rest-api.md): the full endpoint and filter documentation
