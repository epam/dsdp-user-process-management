# AGENTS.md — user-process-management

## Project Overview

**user-process-management** is a Java 21 / Spring Boot 4.1.x REST service that acts as a BPM
gateway between the Diia low-code portal frontend and the underlying Camunda BPM engine. It is a
Maven multi-module project with three modules:

- `process-management` — core business logic library
- `process-history` — process/task history persistence library (PostgreSQL + JPA)
- `bpm-gateway` — the deployable Spring Boot application; depends on both libraries

No TypeScript, Node.js, ESLint, Prettier, or Jest are present. This is a pure Java/Maven project.

---

## Build Commands

```bash
# Compile and run unit tests (fast):
mvn package

# Full build including integration tests:
mvn verify

# Build without any tests:
mvn package -DskipTests

# Build a specific module only:
mvn package -pl process-management
mvn package -pl bpm-gateway

# Run the application locally:
mvn spring-boot:run -Drun.profiles=local
# or after building:
java -jar bpm-gateway/target/bpm-gateway-*.jar
```

---

## Test Commands

### Unit Tests (`*Test.java` under `src/test/java`)

Processed by **maven-surefire-plugin**.

```bash
# Run all unit tests across all modules:
mvn test

# Run all unit tests in a specific module:
mvn test -pl process-management

# Run a single test class:
mvn test -pl process-management -Dtest=UserTaskManagementServiceTest

# Run a single test method:
mvn test -pl process-management -Dtest="UserTaskManagementServiceTest#completeTaskById"

# Run tests matching a pattern:
mvn test -pl bpm-gateway -Dtest="UserTask*"
```

### Integration Tests (`*IT.java` under `src/it/java`)

Processed by **maven-failsafe-plugin**; require `mvn verify`.

```bash
# Run all integration tests:
mvn verify -pl bpm-gateway

# Run a single IT class:
mvn verify -pl bpm-gateway -Dit.test=UserTaskControllerIT

# Run a single IT method:
mvn verify -pl bpm-gateway -Dit.test="UserTaskControllerIT#shouldCountTasks"

# Skip integration tests:
mvn verify -DskipITs
```

### Spring Cloud Contract Tests

Contract Groovy files live at `bpm-gateway/src/test/resources/contracts/`. Base class:
`BaseControllerTest`. Contracts are verified during `mvn verify` via
`spring-cloud-contract-maven-plugin`.

---

## Code Style Guidelines

### Language & Tooling

- **Java 21** — use `var` for local variables wherever the type is clear from context.
- **Lombok** — use extensively to reduce boilerplate. `lombok.config` enables Spring's `@Value`
  to be copied to generated constructors.
- **MapStruct 1.5.x** — compile-time type-safe mappers; all mappers are Spring-managed beans.
- No Checkstyle or PMD plugin is configured; follow the conventions described below.

### Naming Conventions

| Element | Style | Example |
|---|---|---|
| Classes/Interfaces | `PascalCase` | `UserTaskManagementService` |
| Methods/fields | `camelCase` | `completeTaskById` |
| Constants | `UPPER_SNAKE_CASE` | `EMPTY_FORM_DATA` |
| Packages | `lowercase.dotted` | `com.epam.digital.data.platform.bpmgateway` |
| Unit test class | suffix `Test` | `UserTaskManagementServiceTest` |
| Integration test class | suffix `IT` | `UserTaskControllerIT` |
| Remote service interface | prefix or suffix pattern | `UserTaskRemoteService` |
| Remote service implementation | `…Impl` | `UserTaskRemoteServiceImpl` |

### Package Structure

Base package: `com.epam.digital.data.platform.bpmgateway`

```
controller/        — @RestController classes, one per domain area
service/           — @Service business logic
remote/            — interfaces + impl/ for external service calls
mapper/            — MapStruct @Mapper interfaces
model/request/     — request DTOs (POJOs)
model/response/    — response DTOs (POJOs)
exception/         — custom RuntimeException subclasses
exception/handler/ — @RestControllerAdvice exception handler
config/            — @Configuration classes
repository/        — Spring Data JPA repositories
repository/entity/ — JPA @Entity classes
audit/             — audit infrastructure
```

History-specific code lives under the sub-package `bphistory.*` inside `process-history`.

### Imports

1. Project-local classes (`com.epam.digital.*`)
2. External library classes (Spring, Feign, MapStruct, etc.)
3. JDK classes (`java.*`, `jakarta.*`)
4. Lombok annotations
5. Static imports last (test files: `Assertions.*`, `Mockito.*`)

Avoid wildcard imports.

### Dependency Injection

Use **constructor injection exclusively** via `@RequiredArgsConstructor` (Lombok). Never use
`@Autowired` field injection.

```java
@Slf4j
@Service
@RequiredArgsConstructor
public class UserTaskManagementService {
  private final UserTaskRemoteService userTaskRemoteService;
  private final DigitalSignatureRemoteService digitalSignatureRemoteService;
}
```

### Type Annotations

- Annotate public method parameters and return types with `@NonNull` / `@Nullable` from
  `org.jspecify.annotations`.
- Use standard JDK generics (`List`, `Optional`, `Map`, `Set`). Do not use Guava collections.
- Prefer `var` for local variables; keep explicit types on fields and method signatures.

### Logging

Use `@Slf4j` (Lombok) on every service/implementation class. Follow this level convention:

| Level | When |
|---|---|
| `log.info(...)` | Method entry/exit at business level |
| `log.debug(...)` | Internal execution steps |
| `log.trace(...)` | Detailed data/payload dumps |
| `log.warn(...)` | Non-fatal issues (e.g., task not found, signature failed) |
| `log.error(...)` | Unexpected or caught exceptions |

Always log at entry and exit of public service methods.

### Error Handling

- Create specific `RuntimeException` subclasses in the `exception/` package.
- Use `@Getter` (Lombok) to expose typed exception fields.
- Register a handler method in `ApplicationExceptionHandler extends BaseRestExceptionHandler`
  (`@RestControllerAdvice`).
- Every error response must include `traceId` (via `traceService.getRequestId()`).
- Use appropriate HTTP status codes: 404 not found, 409 conflict, 403 forbidden, 422 validation.

```java
@Getter
public class UserTaskNotExistsException extends RuntimeException {
  private final String taskId;
  private final String message;
  public UserTaskNotExistsException(String taskId, String message) {
    this.taskId = taskId;
    this.message = message;
  }
}
```

### MapStruct Mappers

```java
@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.IGNORE)
public interface UserTaskMapper {
  UserTaskResponse toResponse(UserTaskDto dto);
}
```

Always set `unmappedTargetPolicy = ReportingPolicy.IGNORE`. Use `@Mapping`, `@Named`,
`@IterableMapping`, and `@Context` for complex mappings.

### Security Annotations

Use the custom project-level annotations rather than raw SpEL `@PreAuthorize`:

- `@PreAuthorizeOfficer` — officer role
- `@PreAuthorizeCitizen` — citizen role
- `@PreAuthorizeAnySystemRole` — any system role
- `@AuditableController` / `@AuditableException` — audit aspect triggers

### Model / DTO Classes

Use Lombok: `@Data`, `@Getter`, `@Builder`, `@NoArgsConstructor`, `@AllArgsConstructor` as
appropriate. Keep request and response DTOs in separate `request/` and `response/` sub-packages.
Model and exception classes are excluded from Sonar coverage requirements.

---

## Testing Conventions

### Unit Tests

```java
@ExtendWith(MockitoExtension.class)
class UserTaskManagementServiceTest {
  @InjectMocks UserTaskManagementService service;
  @Mock UserTaskRemoteService userTaskRemoteService;
  @Captor ArgumentCaptor<CompleteTaskDto> captor;

  @Test
  void completeTaskById_shouldDelegateToRemoteService() {
    doReturn(expectedDto).when(userTaskRemoteService).getTaskById(TASK_ID);
    var result = service.getTaskById(TASK_ID);
    assertThat(result).isSameAs(expectedDto);
  }
}
```

- Prefer `doReturn(…).when(mock).method(…)` over `when(…).thenReturn(…)`.
- Use `doThrow(…).when(mock).method(…)` for exception scenarios.
- Assert with `assertThat(…)` (AssertJ) and `assertThatThrownBy(…).isInstanceOf(…)`.
- Use `ArgumentCaptor` to verify complex argument values passed to mocks.
- Set up security context via `SecurityContextHolder.getContext().setAuthentication(…)` when needed.

### Integration Tests

- All ITs extend `BaseIT`.
- Annotate with `@SpringBootTest(webEnvironment = RANDOM_PORT)` + `@ActiveProfiles("test")`.
- Use `@AutoConfigureEmbeddedDatabase(provider = ZONKY)` for a real embedded PostgreSQL.
- Mock external HTTP dependencies with `WireMockServer` instances (injected via `@Qualifier`).
- Execute HTTP calls via `MockMvc`; pass JWT via the `X-Access-Token` header.
- `@AfterEach`: reset all WireMock servers and clean up database records.
- `@BeforeAll`: set `TimeZone` to UTC.
- JSON fixtures live under `src/it/resources/json/`.

---

## Configuration & Profiles

| Profile | Purpose | Config file |
|---|---|---|
| *(default)* | Production / k8s | `application.yml` |
| `local` | Local dev (port 8085) | `application-local.yml` |
| `test` | Integration tests | `src/it/resources/application-test.yml` |
| `openapi` | OpenAPI YAML generation | activated during `pre-integration-test` phase |

Tokens are passed in the `X-Access-Token` HTTP header. JWT/Keycloak integration is provided by
`ddm-starter-security`. Structured JSON logging uses `log4j2-json-console.xml` for fluentd ingestion.

---

## No Cursor / Copilot Rules Found

No `.cursorrules`, `.cursor/rules/`, or `.github/copilot-instructions.md` files exist in this
repository at the time this file was created.
