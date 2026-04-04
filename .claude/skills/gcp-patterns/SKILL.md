# GCP Patterns

**When to use:** GCP Secret Manager, Cloud Run config, Cloud SQL, Cloud Trace, Artifact Registry, Workload Identity.

---

## GCP resources

| Resource | Name / Value |
|---|---|
| Project ID | `alphapay-dev-001` |
| Project Number | `1004692383561` |
| Region | `me-central2` |
| Artifact Registry repo | `alphapay` |
| Cloud Run service | `alphapay-bootstrap` |
| Cloud SQL instance | `alphapay-db` (PostgreSQL 16) |
| Cloud SQL database | `demo` |
| Runtime SA | `cloudrun-runtime@alphapay-dev-001.iam.gserviceaccount.com` |
| Deployer SA | `github-actions@alphapay-dev-001.iam.gserviceaccount.com` |

---

## Secret Manager

### Adding a new secret

```bash
# Create secret
echo -n "my-secret-value" | gcloud secrets create my-new-secret \
  --data-file=- --project=alphapay-dev-001

# Grant read access to the runtime SA
gcloud secrets add-iam-policy-binding my-new-secret \
  --member="serviceAccount:cloudrun-runtime@alphapay-dev-001.iam.gserviceaccount.com" \
  --role="roles/secretmanager.secretAccessor" \
  --project=alphapay-dev-001
```

### Referencing in config

```yaml
# application-cloudrun.yml only — never in application.yml or application-local.yml
spring:
  datasource:
    username: ${sm://my-new-secret}
    password: ${sm://alphapay-db-pass}
  security:
    oauth2:
      resourceserver:
        jwt:
          issuer-uri: ${sm://jwt-issuer-uri}
```

### Never use:
- `--set-secrets` or `--set-env-vars` for sensitive values in `gcloud run deploy`
- Hardcoded values in any `application-*.yml` that reflects production

---

## Cloud SQL connection (Cloud Run)

Cloud Run connects via Unix socket using the Cloud SQL proxy sidecar:

```yaml
# application-cloudrun.yml
spring:
  datasource:
    url: >
      jdbc:postgresql:///?cloudSqlInstance=alphapay-dev-001:me-central2:alphapay-db
      &socketFactory=com.google.cloud.sql.postgres.SocketFactory
      &ipTypes=PUBLIC
```

The `postgres-socket-factory` dependency handles authentication automatically using the runtime SA credentials.

**deploy.yml adds the sidecar:**
```yaml
--add-cloudsql-instances=alphapay-dev-001:me-central2:alphapay-db
```

---

## Cloud Trace

Cloud Trace is enabled automatically by `spring-cloud-gcp-starter-trace` when the `cloudrun` profile is active.

```yaml
# application-cloudrun.yml
management:
  tracing:
    sampling:
      probability: 0.1   # 10% in production

spring:
  cloud:
    gcp:
      trace:
        enabled: true
      project-id: alphapay-dev-001
```

Traces appear in: GCP Console → Cloud Trace.

**Local:** Zipkin at `http://localhost:9411` (started via `docker compose up`).

---

## Artifact Registry / Jib

Image is pushed by `publish-image.yml` using Jib (no local Docker daemon needed):

```
me-central2-docker.pkg.dev/alphapay-dev-001/alphapay/alphapay-bootstrap:<git-sha>
me-central2-docker.pkg.dev/alphapay-dev-001/alphapay/alphapay-bootstrap:latest
```

Build locally:
```bash
./gradlew jib \
  -Djib.to.image=me-central2-docker.pkg.dev/alphapay-dev-001/alphapay/alphapay-bootstrap:dev \
  -Djib.to.auth.username=oauth2accesstoken \
  -Djib.to.auth.password=$(gcloud auth print-access-token)
```

---

## Workload Identity Federation (keyless CI/CD)

GitHub Actions authenticates to GCP via OIDC — no stored JSON keys.

```yaml
# In any workflow that needs GCP access:
- uses: google-github-actions/auth@v2
  with:
    workload_identity_provider: >
      projects/1004692383561/locations/global/workloadIdentityPools/github-pool/providers/github-provider
    service_account: github-actions@alphapay-dev-001.iam.gserviceaccount.com
```

The WIF pool trusts tokens from `Alphapaysa/alphapay-bootstrap` only.

---

## Cloud Run deployment

The `deploy.yml` workflow runs automatically after `publish-image.yml` succeeds:

```bash
gcloud run deploy alphapay-bootstrap \
  --image=me-central2-docker.pkg.dev/alphapay-dev-001/alphapay/alphapay-bootstrap:<sha> \
  --region=me-central2 \
  --service-account=cloudrun-runtime@alphapay-dev-001.iam.gserviceaccount.com \
  --add-cloudsql-instances=alphapay-dev-001:me-central2:alphapay-db \
  --set-env-vars=SPRING_PROFILES_ACTIVE=cloudrun,JWT_ISSUER_URI=<var> \
  --min-instances=0 --max-instances=3 \
  --memory=512Mi --cpu=1 --concurrency=80 \
  --no-allow-unauthenticated \
  --project=alphapay-dev-001
```

---

## Profiles

| Profile | When | DB | Secrets | Tracing |
|---|---|---|---|---|
| `local` | `docker compose` + `bootRun` | localhost:5432 | plain (dummy) | Zipkin |
| `cloudrun` | GCP Cloud Run | Cloud SQL socket | Secret Manager | Cloud Trace |
| `test` | `./gradlew check` | Testcontainers | none | disabled |

Activate: `SPRING_PROFILES_ACTIVE=cloudrun` (Cloud Run injects this via env var).

---

## gcloud quick reference

```bash
# Tail Cloud Run logs
gcloud run logs tail alphapay-bootstrap --region=me-central2 --project=alphapay-dev-001

# View latest revision
gcloud run revisions list --service=alphapay-bootstrap --region=me-central2 --project=alphapay-dev-001

# List secrets
gcloud secrets list --project=alphapay-dev-001

# Get secret value
gcloud secrets versions access latest --secret=alphapay-db-pass --project=alphapay-dev-001

# Describe Cloud SQL instance
gcloud sql instances describe alphapay-db --project=alphapay-dev-001
```
