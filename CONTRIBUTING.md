# Contributing to alphapay-bootstrap

## Core rules

- No secrets committed — `.env`, `*.key`, `*.pem`, `application-prod.yml` are gitignored
- CI must be green before requesting review
- Never modify an existing Flyway migration — add a new one

## Branching & PRs

| Branch name | When |
|---|---|
| `feat/<topic>` | New feature |
| `fix/<topic>` | Bug fix |
| `chore/<topic>` | Deps, config, tooling |
| `docs/<topic>` | Documentation only |

- Branch from `main`, PR back to `main`
- Keep PRs small and focused — one concern per PR
- Fill in the PR template (summary + test plan)

## Running checks locally before pushing

```bash
docker compose up -d          # backing services must be running
./gradlew check               # tests + JaCoCo coverage gate
```

CI runs the same `./gradlew check` — if it passes locally it will pass in CI.

## Commit style

```
<type>: <short description>

# Examples
feat: add payment intent endpoint
fix: handle null merchant ID in validation
chore: bump Spring Boot to 3.4.3
docs: update secret management section
```

## Adding dependencies

- Prefer Spring Boot managed versions (no explicit version needed)
- For GCP libraries, use the `spring-cloud-gcp-dependencies` BOM already in `build.gradle`
- After adding a dependency, run `./gradlew dependencyCheckAnalyze` to check for CVEs

## Code conventions

- Package by layer: `domain`, `infrastructure`, `api`
- All new endpoints must have a `@WebMvcTest` covering the happy path and one error case
- New JPA entities go in `domain/`, repositories in `infrastructure/`
- Secrets are never hardcoded — use `${sm://secret-name}` in `application-cloudrun.yml` and a dev value in `application-local.yml`
