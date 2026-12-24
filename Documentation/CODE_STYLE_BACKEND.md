# Backend Code Style (Java / Spring Boot)

Base style: [Google Java Style Guide](https://google.github.io/styleguide/javaguide.html). There is no automatic formatter in the build; [`.editorconfig`](../.editorconfig) sets encoding and indentation, and the rest is checked in review.

## Package structure

Package root: `com.skr1l.backend`. Organize by **business area** at the top level and by **technical layer** underneath, so each feature is easy to locate:

```text
com.skr1l.backend
├── auth/                   sign-in, registration, session cookie, Keycloak client
├── company/                members of a company, tenant resolver
├── config/                 security, OpenAPI, Kafka, Keycloak, Vision client settings
├── exception/              domain exceptions by area, GlobalExceptionHandler, ErrorResponse
├── logging/                logger wrapper over SLF4J
├── <area>/                 product, shelf, shelfStock, imageEvent, purchaseOrder, …
│   ├── controller/         REST controllers — HTTP concerns only
│   ├── service/            interface and its implementation
│   ├── repository/         Spring Data JPA repositories
│   ├── dto/                request/response records (entities are never exposed)
│   ├── enums/              statuses and types
│   └── <Entity>.java       JPA entity
├── planning/               data for the Planning service, import of recommendations
├── vision/                 reception, background processing and stock update from photographs
│   └── kafka/              producer, publisher and listener of image events
└── BackendApplication.java
```

## Naming

| Element | Convention | Example |
|---|---|---|
| Class / interface | `UpperCamelCase` | `StockMovementService` |
| Method / field / parameter | `lowerCamelCase` | `findByShelfId` |
| Constant (`static final`) | `UPPER_SNAKE_CASE` | `MAX_UPLOAD_SIZE_MB` |
| Package | `lowercase`, no underscores | `com.skr1l.backend.inventory` |
| REST controller | `<Resource>Controller` | `ProductController` |
| Service | `<Domain>Service` + `<Domain>ServiceImpl` for CRUD areas; a plain class if there is one implementation and no controller depends on it | `ProductService`, `CameraStockService` |
| Repository | `<Entity>Repository` | `ShelfStockRepository` |
| DTO | `<Entity>RequestDto` / `<Entity>ResponseDto` | `ProductRequestDto`, `ProductResponseDto` |
| Test class | `<ClassUnderTest>Test` (unit) / `...IntegrationTest` | `ProductServiceTest`, `AuthIntegrationTest` |
| Test method | `<method>Should<ExpectedBehavior>When<Condition>` | `createProductShouldThrowExceptionWhenSkuExists` |

## Layering rules

- **Controllers** only: validate input (`@Valid`), call one service method, map the result to an HTTP response. No business logic in controllers.
- **Services** contain business logic and orchestrate repositories. Services depend on other services/repositories, never on controllers or DTOs from other modules.
- **Entities never leave the service layer.** Controllers and clients only ever see DTOs. The conversion is a private method of the service (`toResponseDto`).
- Constructor injection only (`private final` fields) — no `@Autowired` on fields. Lombok's `@RequiredArgsConstructor` is preferred over hand-written constructors.

## Lombok usage

Allowed: `@Getter`, `@Setter`, `@Builder`, `@RequiredArgsConstructor`, `@Slf4j`, `@EqualsAndHashCode` (with explicit `of`/`exclude` on entities to avoid lazy-loading issues).

Avoid `@Data` on JPA entities (it generates `equals`/`hashCode`/`toString` over all fields, which is unsafe with lazy associations and mutable collections) — compose the specific annotations you need instead.

## Validation & error handling

- Validate DTOs with Bean Validation annotations (`@NotNull`, `@Size`, `@Positive`, …) at the controller boundary.
- All exceptions are translated to the common error response documented in [API_GUIDELINES.md](API_GUIDELINES.md) by a single `@RestControllerAdvice` (`exception/GlobalExceptionHandler`). Do not `try/catch` and format error JSON in individual controllers.
- Define domain exceptions per module (e.g. `ProductIsNotFoundException`) instead of throwing generic `RuntimeException`.

## Logging

- Use the project logger over SLF4J: `private static final AppLogger log = LoggerFactory.getLogger(MyClass.class)` from the package `logging`. Never use `System.out.println` / `printStackTrace`.
- Do not log sensitive data (passwords, tokens, full request bodies containing personal data).
- Log at the boundary where the decision is made (e.g. log a message that could not be sent in the producer that sends it), not redundantly at every layer.

## Testing

- Unit tests: JUnit 6.0.3 + Mockito, one test class per production class, Arrange-Act-Assert structure, no Spring context unless necessary.
- Integration tests: load the Spring context and use a real PostgreSQL 17 with the Liquibase migrations ([ADR-0019](adr/0019-tests-with-postgresql-and-coverage-gate.md)). H2 is used only by the test that starts the empty context.
- Test method names describe behavior, not implementation (see naming table above).
- Every new endpoint needs at least: one happy-path controller/integration test and one validation/error-path test.

## Documentation in code

- Public classes and non-trivial public methods in `service` and `controller` packages get a short Javadoc summary — what it does and any non-obvious constraint. Do not restate the method signature in prose.
- REST endpoints are documented for API consumers via OpenAPI annotations, not Javadoc — see [API_GUIDELINES.md](API_GUIDELINES.md).
- No commented-out code committed to `develop`/`main`. Delete it — git history keeps it if it's ever needed again.

## Formatting reference

Indentation is 2 spaces, one class per file. Do not reformat unrelated code in a feature branch: it hides the change in review.
