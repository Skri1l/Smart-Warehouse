# REST API Guidelines & Documentation Standard

These rules apply to every endpoint exposed by `Backend/`. They define both the wire format and how each endpoint must be documented so the OpenAPI spec is always accurate and the frontend can be built against it without reading Java source.

The rules describe the target. Where the backend differs today:

| Rule | State in December 2026 |
|---|---|
| Prefix `/api/v1` | Controllers are mapped at the root; the prefix is added by the proxy on the server and by Vite in development |
| Pagination | Lists are returned whole as JSON arrays |
| Error format with `error`, `path`, `details` | Business errors have `status` and `message`; validation errors use the default body of Spring |
| Everything else | Followed |

## Resource design

- Base path: `/api/v1/...` — the version prefix is mandatory from the first release; bump to `/api/v2` only on a breaking change, and support both during a deprecation window.
- Resources are plural nouns: `/api/v1/products`, `/api/v1/shelves/{shelfId}/stock`. No verbs in URLs (`/api/v1/products/search?query=...` is fine, `/api/v1/getProducts` is not).
- Nest resources only one level deep (`/shelves/{id}/stock`, not `/warehouses/{id}/racks/{id}/shelves/{id}/stock`); prefer a top-level filterable resource for anything deeper.
- Standard HTTP verbs/status codes:

| Verb | Use | Success status |
|---|---|---|
| `GET` | Read one/many, no side effects | `200` |
| `POST` | Create, or trigger an action that isn't idempotent (e.g. `/replenishment/recalculate`) | `201` (create) / `200` (action) |
| `PUT` | Full replace of a resource | `200` |
| `PATCH` | Partial update | `200` |
| `DELETE` | Remove | `204` |

## Pagination & filtering

- List endpoints are paginated by default: `?page=0&size=20` (0-indexed), response wraps results:

```json
{
  "content": [ /* items */ ],
  "page": 0,
  "size": 20,
  "totalElements": 134,
  "totalPages": 7
}
```

- Filtering uses query parameters named after the field (`?category=beverages`), not a generic `filter=` blob.

## Error format

Every non-2xx response should use this shape:

```json
{
  "timestamp": "2026-10-01T12:00:00Z",
  "status": 400,
  "error": "VALIDATION_ERROR",
  "message": "Invalid request",
  "path": "/api/v1/products",
  "details": []
}
```

- `error` is a stable machine-readable code (`VALIDATION_ERROR`, `NOT_FOUND`, `CONFLICT`, `UNAUTHORIZED`, `FORBIDDEN`, …) — frontend code may switch on it. `message` is human-readable and may change wording; do not parse it.
- Produced in one place: `exception/GlobalExceptionHandler` (see [CODE_STYLE_BACKEND.md](CODE_STYLE_BACKEND.md)). Do not build this shape by hand in a controller.

## Authentication

- Every endpoint except `/auth/login`, `/auth/register`, `/auth/logout` and the API description requires a Keycloak access token: in the `Authorization: Bearer <token>` header or, for the web UI, in the cookie `SW_SESSION`. Devices sign in as a user of their company.
- Roles are `WORKER`, `MANAGER` and `ADMIN`. The rules by path are in one place, `SecurityConfig` ([KEYCLOAK.md](KEYCLOAK.md)).
- Data of another company is answered with `404`, not `403`.

## OpenAPI documentation standard

The spec is generated from code via **springdoc-openapi**, not written by hand. Every controller must be annotated so `GET /swagger-ui.html` and `GET /v3/api-docs` are always in sync with the implementation.

### Dependency

```xml
<dependency>
    <groupId>org.springdoc</groupId>
    <artifactId>springdoc-openapi-starter-webmvc-ui</artifactId>
    <version>3.1.1</version>
</dependency>
```

### Required annotations

- `@Tag(name = "Products")` on the controller class — groups endpoints in Swagger UI.
- `@Operation(summary = "...", description = "...")` on every endpoint method — one sentence on what it does, a longer description only if there's a non-obvious rule (e.g. "returns 409 if SKU already exists").
- `@ApiResponse(responseCode = "...", description = "...")` for every status code the endpoint can realistically return, including error cases.
- `@Schema(description = "...")` on DTO fields whose meaning isn't obvious from the name (units, valid ranges, enum meaning) — not on every field.
- `@Parameter(description = "...")` on path/query parameters that aren't self-explanatory.

### Example

```java
@Tag(name = "Products")
@RestController
@RequestMapping("/api/v1/products")
@RequiredArgsConstructor
public class ProductController {

  private final ProductService productService;

  @Operation(summary = "Create a product")
  @ApiResponse(responseCode = "201", description = "Product created")
  @ApiResponse(responseCode = "409", description = "SKU already exists")
  @PostMapping
  public ResponseEntity<ProductResponse> create(@Valid @RequestBody CreateProductRequest request) {
    ProductResponse created = productService.create(request);
    return ResponseEntity.status(HttpStatus.CREATED).body(created);
  }
}
```

### DTO example

```java
public record ProductResponse(
    Long id,
    String sku,
    String name,
    @Schema(description = "Shelf life in days from production date, used by replenishment calculation")
        Integer shelfLifeDays) {}
```

## Versioning & breaking changes

- Additive changes (new optional field, new endpoint) do not require a version bump.
- Breaking changes (removing/renaming a field, changing a type, changing status codes) require a new `/api/v2` path and a `BREAKING CHANGE:` footer in the commit (see [COMMIT_CONVENTION.md](COMMIT_CONVENTION.md)). Keep the previous version running until the frontend has migrated.

## Frontend consumption

The browser UI must not hand-write request/response shapes from memory — all REST calls live in `Frontend/src/api/` (see [CODE_STYLE_FRONTEND.md](CODE_STYLE_FRONTEND.md)), written against the published `/v3/api-docs` schema and re-checked whenever the backend OpenAPI spec changes. UI and API are served from the same origin in production ([ADR-0011](adr/0011-hosted-server-deployment.md)), so the frontend always uses relative paths (`/api/v1/...`) and the backend needs no CORS configuration.
