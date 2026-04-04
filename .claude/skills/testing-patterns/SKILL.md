# Testing Patterns

**When to use:** Writing tests, choosing test type, Testcontainers setup, JWT mocking, coverage gate.

---

## Stack

- JUnit 5 + Spring Boot Test
- Testcontainers (real Postgres) for JPA/integration tests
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

**Prefer `@WebMvcTest` for controllers** — it loads only the web layer, is fast, and catches serialization issues.

---

## Controller test (@WebMvcTest)

```java
@WebMvcTest(PaymentController.class)
class PaymentControllerTest {

    @Autowired MockMvc mvc;
    @MockBean JwtDecoder jwtDecoder;          // REQUIRED — prevents Keycloak network call
    @MockBean PaymentService paymentService;

    @Test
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
    void getPayment_unauthenticated_returns401() throws Exception {
        mvc.perform(get("/v1/payments/1"))
            .andExpect(status().isUnauthorized());
    }

    @Test
    void createPayment_invalidBody_returns400() throws Exception {
        mvc.perform(post("/v1/payments")
                .with(jwt())
                .contentType(APPLICATION_JSON)
                .content("""{"amount": -1}"""))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
    }

    @Test
    void deletePayment_missingAdminRole_returns403() throws Exception {
        mvc.perform(delete("/v1/payments/1")
                .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_USER"))))
            .andExpect(status().isForbidden());
    }
}
```

---

## Repository test (@DataJpaTest + Testcontainers)

```java
@DataJpaTest
@AutoConfigureTestDatabase(replace = NONE)   // use Testcontainers, not H2
@ActiveProfiles("test")
class PaymentRepositoryTest {

    @Autowired PaymentRepository repository;

    @Container
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16")
        .withDatabaseName("demo")
        .withUsername("demo")
        .withPassword("demo");

    @DynamicPropertySource
    static void props(DynamicPropertyRegistry r) {
        r.add("spring.datasource.url", postgres::getJdbcUrl);
        r.add("spring.datasource.username", postgres::getUsername);
        r.add("spring.datasource.password", postgres::getPassword);
    }

    @Test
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

    @Test
    void existsByReference_nonExistent_returnsFalse() {
        assertThat(repository.existsByReference("DOES-NOT-EXIST")).isFalse();
    }
}
```

---

## Integration test (@SpringBootTest)

```java
@SpringBootTest(webEnvironment = RANDOM_PORT)
@AutoConfigureMockMvc
@ActiveProfiles("test")
class PaymentIntegrationTest {

    @Autowired MockMvc mvc;
    @Autowired PaymentRepository repository;

    @Test
    void createThenGetPayment_fullFlow() throws Exception {
        // Create
        mvc.perform(post("/v1/payments")
                .with(jwt().jwt(j -> j.subject("user-1")))
                .contentType(APPLICATION_JSON)
                .content("""{"reference":"INT-001","amount":"250.00","currency":"SAR"}"""))
            .andExpect(status().isCreated());

        // Verify in DB
        assertThat(repository.findByReference("INT-001")).isPresent();

        // Get
        mvc.perform(get("/v1/payments/INT-001").with(jwt()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.amount").value("250.00"));
    }
}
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

## JaCoCo coverage

Current gate: **30%** (enforced in CI via `./gradlew check`).

Check locally:
```bash
./gradlew test jacocoTestReport jacocoTestCoverageVerification
# HTML report: build/reports/jacoco/test/html/index.html
```

When adding new code, write tests that cover at minimum:
- Happy path
- Not found / empty case
- Validation failure (if applicable)
- Unauthenticated access (for new endpoints)

---

## Test naming convention

```
{method}_{scenario}_{expectedOutcome}
```

Examples:
- `findByReference_existing_returnsPayment`
- `createPayment_invalidAmount_returns400`
- `deletePayment_unauthenticated_returns401`
- `processTransfer_insufficientFunds_throwsException`

---

## Running tests

```bash
./gradlew test                           # run all tests
./gradlew test --tests "*.PaymentControllerTest"  # single class
./gradlew check                          # tests + JaCoCo gate (what CI runs)
```

Testcontainers on macOS with Colima — the Gradle build auto-detects and sets `DOCKER_HOST`. If it doesn't, export manually:
```bash
export DOCKER_HOST="unix://${HOME}/.colima/default/docker.sock"
export TESTCONTAINERS_DOCKER_SOCKET_OVERRIDE=/var/run/docker.sock
```
