# Getting Started

Complete onboarding guide for new team members.

---

## Prerequisites

| Tool | Version | Notes |
|---|---|---|
| Java | 21 | Use toolchain — IDE will download it |
| Docker | any | Colima works on macOS |
| `gcloud` CLI | latest | Only needed for GCP work |
| `jq` | any | For parsing tokens in curl examples |

---

## 1. First-time local setup

```bash
git clone git@github.com:Alphapaysa/alphapay-bootstrap.git
cd alphapay-bootstrap

# Start all backing services
docker compose up -d
# This starts:
#   Postgres   → localhost:5432
#   Keycloak   → localhost:8180  (admin/admin)
#   Zipkin     → localhost:9411

# Run the app (uses application-local.yml automatically)
./gradlew bootRun
```

The app starts on `http://localhost:8080`.

---

## 2. Getting a JWT token (local Keycloak)

```bash
TOKEN=$(curl -s -X POST \
  http://localhost:8180/realms/alphapay/protocol/openid-connect/token \
  -d "grant_type=password" \
  -d "client_id=alphapay-bootstrap" \
  -d "client_secret=dev-secret" \
  -d "username=dev" \
  -d "password=devpassword" \
  | jq -r .access_token)

echo $TOKEN   # paste into Swagger or use in curl below
```

---

## 3. Calling the API

```bash
# Public — no token needed
curl http://localhost:8080/ping

# Protected — token required
curl -H "Authorization: Bearer $TOKEN" "http://localhost:8080/echo?q=hello"

# Error handling demo
curl -H "Authorization: Bearer $TOKEN" http://localhost:8080/boom
```

Swagger UI: http://localhost:8080/swagger (click Authorize, paste token)

---

## 4. Running tests

```bash
./gradlew test          # runs all tests + JaCoCo report
./gradlew check         # test + coverage gate (≥30%)
```

Tests use Testcontainers — Docker must be running.
Coverage report: `build/reports/jacoco/test/html/index.html`

---

## 5. Project structure

```
src/main/java/.../
├── AlphaPayBootstrapApplication.java
├── DemoController.java                 ← replace with real controllers
├── domain/
│   └── DemoNote.java                   ← replace with real entities
├── infrastructure/
│   ├── DemoNoteRepository.java         ← replace with real repositories
│   ├── logging/
│   │   └── CorrelationIdFilter.java    ← keep as-is
│   └── security/
│       └── SecurityConfig.java         ← extend with roles/scopes as needed

src/main/resources/
├── application.yml                     ← base config (all profiles)
├── application-local.yml               ← local dev overrides
├── application-cloudrun.yml            ← GCP Cloud Run
├── application-test.yml                ← test overrides
└── db/migration/
    └── V1__init.sql                    ← add new Vn__ files here
```

---

## 6. Adding a database migration

Create a new file following Flyway naming convention:

```
src/main/resources/db/migration/V2__your_description.sql
```

Rules:
- Version numbers must be sequential (`V2__`, `V3__`, ...)
- Never modify an existing migration — always add a new one
- Flyway runs automatically on app startup

---

## 7. Adding a secret

**Step 1** — Store in GCP Secret Manager:
```bash
echo -n "my-secret-value" | gcloud secrets create my-secret-name \
  --project=alphapay-dev-001 --data-file=-
```

**Step 2** — Reference in `application-cloudrun.yml`:
```yaml
some:
  config:
    api-key: ${sm://my-secret-name}
```

**Step 3** — Inject into a Spring bean:
```java
@Value("${some.config.api-key}")
private String apiKey;
```

For local dev, set the value in `application-local.yml` (use a dev/dummy value — never real credentials).

---

## 8. Viewing traces locally

After `docker compose up -d`, open **http://localhost:9411** (Zipkin).

Every request generates a trace. Click any trace to see spans, timing, and correlated log fields (`traceId`, `spanId`, `correlationId`).

---

## 9. CI/CD overview

| Workflow | Trigger | What it does |
|---|---|---|
| `ci.yml` | PR + push to `main` | Test, JaCoCo gate, Jib build, Trivy scan |
| `publish-image.yml` | Push to `main` | Build + push image to GCP Artifact Registry |
| `deploy.yml` | After publish succeeds | Deploy image to Cloud Run |

All workflows authenticate to GCP via **Workload Identity Federation** — no service account keys stored in GitHub.

---

## 10. Checklist when creating a new microservice from this template

- [ ] Clone / fork this repo and rename (`alphapay-<service-name>`)
- [ ] Update `settings.gradle` → `rootProject.name`
- [ ] Update `build.gradle` → `description`
- [ ] Update `IMAGE_NAME` / `CLOUD_RUN_SERVICE` in `publish-image.yml` and `deploy.yml`
- [ ] Update `application-cloudrun.yml` → Cloud SQL instance name (or remove if no DB)
- [ ] Create GCP resources:
  ```bash
  # Artifact Registry repo (if first service)
  gcloud artifacts repositories create alphapay --repository-format=docker --location=me-central2

  # New Cloud SQL DB (if service needs its own DB)
  gcloud sql databases create <service-db-name> --instance=alphapay-db

  # Service-specific secrets
  gcloud secrets create <service>-db-user --data-file=-
  gcloud secrets create <service>-db-pass --data-file=-
  ```
- [ ] Set `JWT_ISSUER_URI` in GitHub repository variables (`Settings → Variables → Actions`)
- [ ] Add team members to `CODEOWNERS`
- [ ] Run `./gradlew check` — must be green before first PR
