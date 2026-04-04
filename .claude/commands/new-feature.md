Scaffold a complete feature for the alphapay-bootstrap microservice.

Feature name: $ARGUMENTS

## What to do

1. **Clarify scope first** — ask the user for:
   - Entity fields (name + type)
   - Any custom repository query methods needed
   - REST endpoint paths and HTTP methods
   - Whether any endpoint should be public (no JWT)

2. **Generate in this order**, following project conventions:

### Domain layer (`src/main/java/.../domain/`)

- **Entity** (`{Name}.java`) — `@Entity`, `@Table`, `@Id @GeneratedValue`, use `Instant` for timestamps, `BigDecimal` for money, never `double`
- **Repository** (`{Name}Repository.java`) — extends `JpaRepository<{Name}, Long>`, add only query methods that are actually needed
- **Service** (`{Name}Service.java`) — `@Service`, `@Transactional(readOnly = true)` at class level, `@Transactional` on write methods, constructor injection

### API layer (`src/main/java/.../api/`)

- **Request/Response DTOs** — Java records, no entity exposure
- **Controller** (`{Name}Controller.java`) — `@RestController`, `@RequestMapping("/v1/{names}")`, `@Valid` on request bodies, return DTOs never entities, 201 on create, `GlobalExceptionHandler` handles errors (no try/catch)

### Infrastructure

- **Flyway migration** (`src/main/resources/db/migration/`) — find the current highest `Vn__` number and create `V{n+1}__{feature_name}.sql`; CREATE TABLE only, no data

### Tests

- **Controller test** — `@WebMvcTest`, `@Import(SecurityConfig.class)`, `@MockBean JwtDecoder`, `@MockBean {Name}Service`, `@DisplayName` on every test, cover: happy path, 401 unauthenticated, 400 validation failure
- **Repository test** — `@Testcontainers`, `@DataJpaTest`, `@ServiceConnection`, `@AutoConfigureTestDatabase(replace = NONE)`, `@ActiveProfiles("test")`, `@DisplayName` on every test
- **BDD feature file** (`src/test/resources/features/{name}.feature`) — happy path, unauthenticated rejection, at minimum

## Constraints

- Never hardcode secrets or credentials
- Never modify existing Flyway migrations
- Never expose JPA entities directly from controllers
- Always add `@DisplayName` to every test method
- Check `build.gradle` before adding new dependencies
- Check existing migrations for the correct next version number
