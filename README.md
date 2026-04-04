# alphapay-bootstrap

Production-grade Spring Boot microservice template for AlphaPay — Java 21, PostgreSQL, Flyway, JWT auth, GCP Cloud Run.

## Quick start

**Prerequisites:** Java 21, Docker

```bash
git clone git@github.com:Alphapaysa/alphapay-bootstrap.git
cd alphapay-bootstrap
docker compose up -d          # Postgres + Keycloak + Zipkin
./gradlew bootRun             # starts on :8080
```

Get a token and call the API:

```bash
TOKEN=$(curl -s -X POST http://localhost:8180/realms/alphapay/protocol/openid-connect/token \
  -d "grant_type=password&client_id=alphapay-bootstrap&client_secret=dev-secret&username=dev&password=devpassword" \
  | jq -r .access_token)

curl -H "Authorization: Bearer $TOKEN" "http://localhost:8080/echo?q=hello"
```

## Testing

```bash
./gradlew test           # fast unit + slice tests — no Docker needed
./gradlew cucumberTest   # BDD acceptance tests — requires Docker (Colima or Docker Desktop)
./gradlew check          # both + coverage gate (CI runs this)
```

Cucumber reports are written to `build/reports/cucumber/` after each `cucumberTest` run:
- `cucumber.html` — human-readable scenario results
- `cucumber.json` — CI dashboard integration
- `cucumber-junit.xml` — GitHub Actions test summary

Feature files (living documentation) are in `src/test/resources/features/`.

---

## Troubleshooting

### Colima: tests fail with "Could not find a valid Docker environment"

Testcontainers uses Colima's Docker socket. If Colima was previously killed or crashed, the disk lock may be stale and `colima start` will fail silently.

**Fix:**
```bash
colima stop --force
colima start
```

Then re-run `./gradlew test`. No project config changes needed — Testcontainers auto-detects the Colima socket at `~/.colima/default/docker.sock`.

---

## Docs

- [Getting Started](docs/GETTING_STARTED.md) — full onboarding guide
- [Contributing](CONTRIBUTING.md) — branching, PRs, conventions
- [API Docs](http://localhost:8080/swagger) — Swagger UI (local)

## Tech stack

| Concern | Technology |
|---|---|
| Runtime | Java 21, Spring Boot 3.4 |
| Database | PostgreSQL 16 + Flyway |
| Auth | JWT / OAuth2 Resource Server (Keycloak local, configurable) |
| Secrets | GCP Secret Manager (`sm://` syntax) |
| Tracing | Micrometer + Cloud Trace (Zipkin locally) |
| Logging | Logback + Logstash JSON encoder |
| Container | Jib → GCP Artifact Registry |
| Deploy | GitHub Actions → Cloud Run |
| Security scan | Trivy (image) + OWASP (deps) |
