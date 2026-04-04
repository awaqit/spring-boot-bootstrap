# CLAUDE.md

Project instructions for Claude Code.

---

## Project

**alphapay-bootstrap** — Production-grade Spring Boot microservice template for AlphaPaySA FinTech.
Used by the team to scaffold new microservices. All "Demo" code is placeholder — replace with real business logic.

- **Repo:** `Alphapaysa/alphapay-bootstrap`
- **GCP Project:** `alphapay-dev-001` (Project Number: `1004692383561`)
- **Region:** `me-central2`
- **Runtime:** Java 21, Spring Boot 3.4.2

---

## Stack

| Concern | Technology |
|---|---|
| Database | PostgreSQL 16 + Flyway + Spring Data JPA |
| Auth | Spring OAuth2 Resource Server (JWT) — Keycloak locally |
| Secrets | GCP Secret Manager via `sm://` syntax (Spring Cloud GCP 5.10.0) |
| Tracing | Micrometer + Brave → Cloud Trace (GCP) / Zipkin (local) |
| Logging | Logback + `logstash-logback-encoder` — structured JSON, MDC includes `traceId`, `correlationId` |
| Container | Jib → GCP Artifact Registry (`me-central2-docker.pkg.dev/alphapay-dev-001/alphapay/`) |
| Deploy | GitHub Actions → Cloud Run |
| Security scan | Trivy (image) + OWASP Dependency Check |

---

## Key files

| Path | Purpose |
|---|---|
| `build.gradle` | All dependencies and build config |
| `src/main/resources/application.yml` | Base config (all profiles) |
| `src/main/resources/application-local.yml` | Local dev — Postgres + Keycloak + Zipkin |
| `src/main/resources/application-cloudrun.yml` | GCP Cloud Run — Secret Manager, Cloud Trace, Cloud SQL |
| `src/main/resources/application-test.yml` | Test overrides — Cloud SQL disabled, tracing disabled |
| `src/main/resources/db/migration/` | Flyway migrations (V1__, V2__, ...) |
| `.github/workflows/ci.yml` | Test + scan on PR and push to main |
| `.github/workflows/publish-image.yml` | Build + push image to GAR on push to main |
| `.github/workflows/deploy.yml` | Deploy to Cloud Run after publish succeeds |
| `keycloak/alphapay-realm.json` | Auto-imported Keycloak realm for local dev |
| `docs/GETTING_STARTED.md` | Full onboarding guide |

---

## GCP infrastructure

| Resource | Name |
|---|---|
| Artifact Registry repo | `alphapay` |
| Cloud Run service | `alphapay-bootstrap` |
| Cloud SQL instance | `alphapay-db` (PostgreSQL 16) |
| Cloud SQL database | `demo` |
| WIF Pool | `github-pool` |
| WIF Provider | `github-provider` |
| Deployer SA | `github-actions@alphapay-dev-001.iam.gserviceaccount.com` |
| Runtime SA | `cloudrun-runtime@alphapay-dev-001.iam.gserviceaccount.com` |

---

## Conventions

### Packages

```
api/           ← Controllers + DTOs + error handling (GlobalExceptionHandler)
domain/        ← Entity + Repository + Service (full domain slice together)
infrastructure/← Filters, logging, security config (no repositories here)
```

> Services with Kafka or Redis also add `messaging/`, `outbox/`, and `config/` (KafkaConfig, RedisConfig) — see `microservice-repo-structure.md`.

### Secrets
- Never hardcode secrets
- GCP: `${sm://secret-name}` in `application-cloudrun.yml`
- Local: plain value in `application-local.yml` (dev/dummy only)
- `.env`, `*.key`, `*.pem`, `application-prod.yml` are gitignored

### Database migrations
- Files: `src/main/resources/db/migration/V{n}__{describe_the_change}.sql`
- Example: `V1__create_demo_notes.sql`, `V2__add_status_column.sql`
- Never modify an existing migration — always add a new one
- Flyway runs automatically on startup
- Note: `V1__init.sql` in this template violates the naming rule (already applied, cannot rename — use correct naming from V2 onward)

### Tests

**Controller slice (`@WebMvcTest`):**
```java
@WebMvcTest(MyController.class)
@Import(SecurityConfig.class)          // required — WebMvcTest does not auto-load it
@TestPropertySource(properties = "spring.cloud.gcp.sql.enabled=false")
class MyControllerTest {
    @MockBean JwtDecoder jwtDecoder;   // prevents issuer-uri OIDC discovery
    // use jwt() post-processor for authenticated requests
}
```

**Repository slice (`@DataJpaTest`) and full context (`@SpringBootTest`):**
```java
@Testcontainers
@DataJpaTest(...)                      // or @SpringBootTest
@AutoConfigureTestDatabase(replace = NONE)
@ActiveProfiles("test")
class MyRepositoryTest {
    @Container
    @ServiceConnection                 // wires datasource automatically — no @DynamicPropertySource needed
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16");
}
```

- `@SpringBootTest` also needs `@MockBean JwtDecoder` so the full context boots without a real Keycloak
- Coverage gate: 30% minimum (raise to 60% over time)

### BDD — Cucumber acceptance tests

Feature files live in `src/test/resources/features/` — one file per functional area.
Step definitions live in `src/test/java/.../bdd/steps/` — split by concern (request, response, common auth).

**Key rules:**
- `CucumberSpringConfig` is the single Spring context entry point — never create a second `@CucumberContextConfiguration`
- `ScenarioContext` (`@ScenarioScope`) is the only way to share state between step classes — never use instance fields for cross-step state
- `DatabaseCleanupHooks` runs `@Before` each scenario — tests must be independent and order-agnostic
- Unit tests (`@WebMvcTest`) and Cucumber tests serve different purposes — keep both

**Commands:**
- `./gradlew test` — fast unit + slice tests only (no Docker needed)
- `./gradlew cucumberTest` — Cucumber acceptance tests (requires Docker)
- `./gradlew check` — both + coverage gate

**Reports** generated in `build/reports/cucumber/`:

| File | Use |
|---|---|
| `cucumber.html` | Human-readable scenario results |
| `cucumber.json` | CI dashboard integration |
| `cucumber-junit.xml` | GitHub Actions test summary |

**Unit test naming:** use `@DisplayName("business-language description")` on every `@Test` method.

**What NOT to do:**
- Do not use `@SpringBootTest` in step definition classes — only `CucumberSpringConfig` bootstraps the context
- Do not use `@Transactional` on scenarios to roll back — use `DatabaseCleanupHooks` instead

### CI/CD
- `./gradlew check` = tests + JaCoCo gate (what CI runs)
- Trivy scans the Jib-built image for CRITICAL/HIGH CVEs
- Publish workflow pushes image tagged with `github.sha` + `latest`
- Deploy workflow triggers automatically after publish succeeds via `workflow_run`

---

## Local dev

```bash
docker compose up -d      # Postgres :5432, Keycloak :8180, Zipkin :9411
./gradlew bootRun         # app on :8080

# Get JWT
TOKEN=$(curl -s -X POST http://localhost:8180/realms/alphapay/protocol/openid-connect/token \
  -d "grant_type=password&client_id=alphapay-bootstrap&client_secret=dev-secret&username=dev&password=devpassword" \
  | jq -r .access_token)

curl -H "Authorization: Bearer $TOKEN" "http://localhost:8080/echo?q=hello"
```

---

## What NOT to do

- Do not commit to `main` directly — always PR
- Do not skip `./gradlew check` before pushing
- Do not add `@SuppressWarnings` to hide security issues
- Do not store credentials in `application-local.yml` that mirror production values
- Do not modify existing Flyway migration files
- Do not put repositories in `infrastructure/` — they belong in `domain/`
- Do not use `permitAll()` alone for public endpoints with `oauth2ResourceServer` — use `WebSecurityCustomizer.ignoring()` instead
