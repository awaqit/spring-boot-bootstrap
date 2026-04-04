# Testing Patterns

**When to use:** Writing tests, choosing test type, Testcontainers setup, JWT mocking, BDD/Cucumber, coverage gate.

---

## Stack

- JUnit 5 + Spring Boot Test
- Testcontainers (real Postgres) for JPA/integration/BDD tests
- Cucumber 7.22.2 for BDD acceptance tests
- `spring-security-test` for JWT mocking
- JaCoCo coverage gate: **30% minimum** (target: 60%)
- CI runs: `./gradlew check`

---

## Test type selection

| Test type | Annotation | When to use | Speed |
|---|---|---|---|
| Unit | plain JUnit / Mockito | Business logic, pure functions | Fast |
| Controller | `@WebMvcTest` | REST layer, serialization, auth rules | Fast |
| Repository | `@DataJpaTest` | JPA queries, Flyway migrations | Medium |
| Integration | `@SpringBootTest` | Full stack, cross-layer flows | Slow |
| BDD | Cucumber + `@SpringBootTest` | Acceptance scenarios, living docs | Slow |

**Prefer `@WebMvcTest` for controllers** — loads only the web layer, fast, catches serialization issues.

---

## Controller test (@WebMvcTest)

```java
@WebMvcTest(PaymentController.class)
@Import(SecurityConfig.class)                  // REQUIRED — SecurityConfig is not auto-loaded in slice tests
@TestPropertySource(properties = "spring.cloud.gcp.sql.enabled=false")
class PaymentControllerTest {

    @Autowired MockMvc mvc;
    @MockBean JwtDecoder jwtDecoder;          // REQUIRED — prevents Keycloak network call
    @MockBean PaymentService paymentService;

    @Test
    @DisplayName("GET /v1/payments/{id} with valid JWT returns 200")
    void getPayment_authenticated_returns200() throws Exception {
        given(paymentService.findById(1L))
            .willReturn(new PaymentResponse(1L, "PAY-001", new BigDecimal("100.00"), "SAR", PENDING));

        mvc.perform(get("/v1/payments/1")
                .with(jwt().jwt(j -> j.subject("user-123"))))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.reference").value("PAY-001"))
            .andExpect(jsonPath("$.amount").value("100.00"));
    }

    @Test
    @DisplayName("GET /v1/payments/{id} without token returns 401")
    void getPayment_unauthenticated_returns401() throws Exception {
        mvc.perform(get("/v1/payments/1"))
            .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("POST /v1/payments with invalid body returns 400 VALIDATION_ERROR")
    void createPayment_invalidBody_returns400() throws Exception {
        mvc.perform(post("/v1/payments")
                .with(jwt())
                .contentType(APPLICATION_JSON)
                .content("""{"amount": -1}"""))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
    }

    @Test
    @DisplayName("DELETE /v1/payments/{id} without ADMIN role returns 403")
    void deletePayment_missingAdminRole_returns403() throws Exception {
        mvc.perform(delete("/v1/payments/1")
                .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_USER"))))
            .andExpect(status().isForbidden());
    }
}
```

> **Security note:** `@WebMvcTest` does not load `SecurityConfig` automatically. Always add `@Import(SecurityConfig.class)`.
> For truly public endpoints (no JWT required), use `WebSecurityCustomizer.ignoring()` in `SecurityConfig` — not `permitAll()`.
> `permitAll()` still goes through `BearerTokenAuthenticationFilter` and will return 401 if a token is present but invalid.

---

## Repository test (@DataJpaTest + Testcontainers)

```java
@Testcontainers
@DataJpaTest(properties = {
    "spring.flyway.enabled=true",
    "spring.flyway.locations=classpath:db/migration"
})
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
class PaymentRepositoryTest {

    @Container
    @ServiceConnection                          // Auto-wires datasource — no @DynamicPropertySource needed
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16")
        .withDatabaseName("demo")
        .withUsername("demo")
        .withPassword("demo");

    @Autowired PaymentRepository repository;

    @Test
    @DisplayName("findByReference returns payment when it exists")
    void findByReference_existing_returnsPayment() {
        var saved = repository.save(Payment.builder()
            .reference("PAY-001")
            .amount(new BigDecimal("100.00"))
            .currency("SAR")
            .status(PENDING)
            .build());

        var found = repository.findByReference("PAY-001");
        assertThat(found).isPresent()
            .get()
            .extracting(Payment::getId)
            .isEqualTo(saved.getId());
    }
}
```

> **`@ServiceConnection`** (Spring Boot 3.1+) replaces `@DynamicPropertySource` boilerplate entirely.
> The container must be annotated with both `@Container` and `@ServiceConnection`.

---

## Integration test (@SpringBootTest)

```java
@Testcontainers
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK)
@AutoConfigureMockMvc
@ActiveProfiles("test")
class PaymentIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16")
        .withDatabaseName("demo")
        .withUsername("demo")
        .withPassword("demo");

    @MockBean JwtDecoder jwtDecoder;
    @Autowired MockMvc mvc;
    @Autowired PaymentRepository repository;

    @Test
    @DisplayName("Full create-then-get flow persists payment correctly")
    void createThenGetPayment_fullFlow() throws Exception {
        mvc.perform(post("/v1/payments")
                .with(jwt().jwt(j -> j.subject("user-1")))
                .contentType(APPLICATION_JSON)
                .content("""{"reference":"INT-001","amount":"250.00","currency":"SAR"}"""))
            .andExpect(status().isCreated());

        assertThat(repository.findByReference("INT-001")).isPresent();

        mvc.perform(get("/v1/payments/INT-001").with(jwt()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.amount").value("250.00"));
    }
}
```

---

## BDD / Cucumber acceptance tests

Feature files live in `src/test/resources/features/` and serve as **living documentation**.

### Feature file (src/test/resources/features/payment.feature)

```gherkin
Feature: Payment processing
  Authenticated users can create and retrieve payments.
  All payment operations require a valid JWT token.

  Background:
    Given I am an authenticated user

  Scenario: Create a payment returns 201 with the saved reference
    When I POST to "/v1/payments" with body '{"reference":"PAY-001","amount":"100.00","currency":"SAR"}'
    Then the response status is 201
    And the response JSON field "reference" is "PAY-001"

  Scenario: Unauthenticated payment creation is rejected
    Given I am not authenticated
    When I POST to "/v1/payments" with body '{"reference":"PAY-002","amount":"50.00","currency":"SAR"}'
    Then the response status is 401
```

### Cucumber Spring config (src/test/java/.../bdd/CucumberSpringConfig.java)

```java
@CucumberContextConfiguration
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK)
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Testcontainers
public class CucumberSpringConfig {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16")
        .withDatabaseName("demo")
        .withUsername("demo")
        .withPassword("demo");

    @MockBean JwtDecoder jwtDecoder;
}
```

### Scenario context (src/test/java/.../bdd/ScenarioContext.java)

```java
@Component
@ScenarioScope                      // New instance per scenario — clean state automatically
public class ScenarioContext {
    private ResultActions lastResult;
    private boolean authenticated = false;
    // getters/setters
}
```

### Database cleanup (src/test/java/.../bdd/DatabaseCleanupHooks.java)

```java
public class DatabaseCleanupHooks {
    @Autowired PaymentRepository paymentRepository;

    @Before                         // io.cucumber.java.Before — runs before each scenario
    public void cleanDatabase() {
        paymentRepository.deleteAll();
    }
}
```

### Reporting (src/test/resources/junit-platform.properties)

```properties
cucumber.glue=com.alphapaysa.alphapayBootstrap.bdd
cucumber.plugin=pretty,\
  html:build/reports/cucumber/cucumber.html,\
  json:build/reports/cucumber/cucumber.json,\
  junit:build/reports/cucumber/cucumber-junit.xml
cucumber.publish.enabled=false
```

Reports after `./gradlew cucumberTest`:
- `build/reports/cucumber/cucumber.html` — human-readable scenario results
- `build/reports/cucumber/cucumber.json` — CI dashboard integration
- `build/reports/cucumber/cucumber-junit.xml` — GitHub Actions test summary

---

## Gradle task split

```bash
./gradlew test           # fast unit + slice tests — no Docker needed
./gradlew cucumberTest   # BDD acceptance tests — requires Docker (Colima or Docker Desktop)
./gradlew check          # both + JaCoCo gate (what CI runs)
./gradlew test --tests "*.PaymentControllerTest"   # single class
```

```groovy
// build.gradle
tasks.named('test') {
    useJUnitPlatform { excludeEngines 'cucumber' }
}
tasks.register('cucumberTest', Test) {
    useJUnitPlatform { includeEngines 'cucumber' }
}
tasks.named('check') { dependsOn tasks.cucumberTest }
```

---

## JWT test helpers

```java
// Simple authenticated request
.with(jwt())

// With subject claim
.with(jwt().jwt(j -> j.subject("user-123")))

// With custom claims
.with(jwt().jwt(j -> j
    .subject("user-123")
    .claim("email", "dev@alphapay.sa")
    .claim("realm_access", Map.of("roles", List.of("USER", "ADMIN")))))

// With Spring Security authorities
.with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN")))
```

---

## Test naming convention

```
{method}_{scenario}_{expectedOutcome}
```

Always add `@DisplayName` for readable CI output:

```java
@Test
@DisplayName("findByReference returns empty when payment does not exist")
void findByReference_nonExistent_returnsEmpty() { ... }
```

---

## JaCoCo coverage

Current gate: **30%** (enforced in CI via `./gradlew check`).

```bash
./gradlew test jacocoTestReport jacocoTestCoverageVerification
# HTML report: build/reports/jacoco/test/html/index.html
```

Minimum test coverage per new code:
- Happy path
- Not found / empty case
- Validation failure (if applicable)
- Unauthenticated access (for new endpoints)

---

## Colima troubleshooting

Testcontainers auto-detects Colima's Docker socket at `~/.colima/default/docker.sock`. If tests fail with "Could not find a valid Docker environment":

```bash
colima stop --force
colima start
```

Do **not** add manual `DOCKER_HOST` exports or hardcode the socket in `testcontainers.properties` — auto-detection works correctly once Colima is running.