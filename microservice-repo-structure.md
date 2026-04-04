# Microservice Repo Structure

Standard repo structure for all AlphaPay microservices.

All service repos are cloned from `alphapay-bootstrap` and follow this layout.

---

## Standard layout (all services)

```
{service-name}/
├── src/
│   ├── main/
│   │   ├── java/sa/alphapay/{service}/
│   │   │   ├── api/                    ← Controllers + DTOs
│   │   │   │   ├── {Domain}Controller.java
│   │   │   │   └── dto/
│   │   │   ├── domain/                 ← Business logic
│   │   │   │   ├── {Entity}.java
│   │   │   │   ├── {Entity}Repository.java
│   │   │   │   └── {Entity}Service.java
│   │   │   ├── integration/            ← External API clients (if needed)
│   │   │   │   └── {Provider}Client.java
│   │   │   ├── messaging/              ← Kafka producers + consumers
│   │   │   │   ├── EventPublisher.java
│   │   │   │   └── {Event}Consumer.java
│   │   │   ├── outbox/                 ← Outbox pattern (services that publish events)
│   │   │   │   ├── OutboxEvent.java
│   │   │   │   └── OutboxPublisher.java
│   │   │   └── config/
│   │   │       ├── SecurityConfig.java
│   │   │       ├── KafkaConfig.java
│   │   │       └── RedisConfig.java
│   │   └── resources/
│   │       ├── application.yml
│   │       ├── application-dev.yml
│   │       ├── application-staging.yml
│   │       └── db/migration/           ← Flyway (services with DB only)
│   │           ├── V1__create_{table}.sql
│   │           └── V2__...
│   └── test/
│       ├── integration/            ← Testcontainers (Postgres + Redis + WireMock)
│       └── unit/
├── Dockerfile                  ← JIB builds from alphapay-base-jre:21
├── build.gradle
├── docker-compose.yml          ← Local dev (Postgres + Redis + Keycloak + WireMock)
├── CLAUDE.md                   ← Claude Code context for this service
├── README.md
└── .github/workflows/
    ├── ci.yml                  ← lint + test + build on PR
    └── deploy.yml              ← build + push + deploy on merge to main
```

---

## Per-service variations

| Service | Has DB | Has Kafka publish | Has Kafka consume | Has outbox | External clients |
| --- | --- | --- | --- | --- | --- |
| api-gateway | No | No | No | No | Keycloak |
| identity-service | Yes | Yes | No | Yes | Nafath, Yakeen, Elm, Unifonic |
| wallet-service | Yes | Yes | Yes | Yes | None |
| payment-service | Yes | Yes | No | Yes | None (via integration-service) |
| integration-service | No | Yes | Yes | No | HyperPay, Elm, Nafath |
| notification-service | No | No | Yes | No | Unifonic, Email provider |
| reporting-service | No (read replicas) | No | Yes | No | None |

---

## Package naming

```
sa.alphapay.{service}

Examples:
  sa.alphapay.identity
  sa.alphapay.wallet
  sa.alphapay.payment
  sa.alphapay.integration
  sa.alphapay.notification
  sa.alphapay.reporting
  sa.alphapay.gateway
```

---

## application.yml standard sections

```yaml
spring:
  application:
    name: {service-name}
  datasource:                          # services with DB only
    url: ${DB_URL}
    username: ${DB_USERNAME}
    password: ${DB_PASSWORD}
  jpa:
    hibernate:
      ddl-auto: validate               # Flyway owns schema, never Hibernate
  kafka:
    bootstrap-servers: ${KAFKA_BOOTSTRAP_SERVERS}
    properties:
      sasl.mechanism: PLAIN
      sasl.jaas.config: ${KAFKA_SASL_JAAS}
  data:
    redis:
      host: ${REDIS_HOST}
      port: ${REDIS_PORT}
      password: ${REDIS_AUTH_STRING}
  security:
    oauth2:
      resourceserver:
        jwt:
          issuer-uri: ${KEYCLOAK_ISSUER_URL}

management:
  endpoints:
    web:
      exposure:
        include: health,info,metrics,prometheus
  tracing:
    sampling:
      probability: 1.0                 # Cloud Trace

logging:
  pattern:
    console: json                      # Cloud Logging structured format
```

---

## Flyway migration naming

```
V{n}__{description_with_underscores}.sql

V1__create_users.sql
V2__create_kyc_verifications.sql
V3__add_id_number_unique_constraint.sql
```

Rules:

- Never edit an applied migration
- Always additive — no DROP without careful review
- One concern per migration file

---

## docker-compose.yml local dev pattern

Each service docker-compose includes only what that service needs:

| Service | Postgres | Redis | Keycloak | WireMock |
| --- | --- | --- | --- | --- |
| api-gateway | No | Yes | Yes | Yes |
| identity-service | Yes | Yes | Yes | Yes (Nafath + Yakeen + Elm + Unifonic stubs) |
| wallet-service | Yes | Yes | Yes | No |
| payment-service | Yes | Yes | Yes | Yes (HyperPay stub) |
| integration-service | No | No | No | No |
| notification-service | No | No | No | Yes (Unifonic stub) |
| reporting-service | No (uses read replica) | No | Yes | No |

---

## [CLAUDE.md](http://CLAUDE.md) per service

Each service has a `CLAUDE.md` that covers:

- Purpose and boundaries of this service
- What to keep and remove from bootstrap
- DB tables and Flyway migration list
- Kafka topics published and consumed
- External integrations owned
- Key business rules (e.g. monthly limits, fraud rules)
- What NOT to build here

> **Note:** `alphapay-admin` is a React app — not a Spring Boot service. It has its own repo but does not follow this microservice structure. It communicates with services via the api-gateway REST API using an admin Keycloak role.
> 

> Next: Create ADR-022 through ADR-026, then open each service repo in Claude Code with the service-specific [CLAUDE.md](http://CLAUDE.md) to scaffold. Start with identity-service.
>