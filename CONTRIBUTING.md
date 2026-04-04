# Contributing to alphapay-bootstrap

## Goals
This repository is a production-grade bootstrap for AlphaPaySA  Every change must keep the repo:
- Cloneable and runnable quickly
- Secure (no secrets committed)
- CI-green (tests must pass)

## Workflow
1. Create a branch from `main`
  - Naming: `feat/<topic>`, `fix/<topic>`, `chore/<topic>`, `docs/<topic>`
2. Keep PRs small and focused.
3. Ensure CI passes before requesting review.

## Local development
### Prerequisites
- Java 21
- Docker (Colima supported on macOS)

### Run (dev)
```bash
docker compose up -d
./gradlew bootRun
