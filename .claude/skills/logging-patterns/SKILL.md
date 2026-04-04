# Logging Patterns

**When to use:** Adding logs, debugging, structured log setup, MDC fields, correlation IDs, log analysis.

---

## Stack

- Logback + `logstash-logback-encoder:7.4`
- Outputs structured JSON to stdout
- MDC fields included automatically: `traceId`, `spanId`, `correlationId`
- `CorrelationIdFilter` injects `X-Correlation-Id` header → MDC on every request

---

## Basic logging

```java
@Slf4j  // Lombok — creates: private static final Logger log = LoggerFactory.getLogger(...)
@Service
public class PaymentService {

    public void processPayment(String reference, BigDecimal amount) {
        log.info("Processing payment reference={} amount={}", reference, amount);
        try {
            // ... business logic
            log.info("Payment processed successfully reference={}", reference);
        } catch (Exception e) {
            log.error("Payment processing failed reference={}", reference, e);
            throw e;
        }
    }
}
```

---

## Structured logging with StructuredArguments

For separate JSON keys instead of inline strings:

```java
import static net.logstash.logback.argument.StructuredArguments.kv;
import static net.logstash.logback.argument.StructuredArguments.v;

log.info("Payment processed {}", kv("reference", reference));
// JSON output: {"message":"Payment processed","reference":"PAY-001",...}

log.info("Transfer complete {} {} {}",
    kv("from", fromAccount),
    kv("to", toAccount),
    kv("amount", amount));
```

---

## MDC — trace and correlation

The following MDC keys are populated automatically:

| Key | Source |
|---|---|
| `traceId` | Micrometer Brave (injected by tracing filter) |
| `spanId` | Micrometer Brave |
| `correlationId` | `CorrelationIdFilter` (reads `X-Correlation-Id` header or generates UUID) |

Manually adding context (e.g. after JWT auth):

```java
MDC.put("userId", jwt.getSubject());
MDC.put("clientIp", request.getRemoteAddr());
try {
    // handle request
} finally {
    MDC.remove("userId");  // always clean up
    MDC.remove("clientIp");
}
```

Use a filter or `HandlerInterceptor` for this — not controller code.

---

## Correlation ID filter (already exists)

`CorrelationIdFilter` in `infrastructure/logging/`:
- Reads `X-Correlation-Id` from request header
- Generates UUID if absent
- Injects into MDC as `correlationId`
- Echoes back in response header
- Cleans MDC in `finally`

**Don't duplicate this logic.** If you need an additional MDC field per request, add it there.

---

## Log levels

| Level | When |
|---|---|
| `ERROR` | Unexpected exceptions that require attention; external dependency failures |
| `WARN` | Recoverable issues, retries, deprecated usage |
| `INFO` | Business events (payment created, transfer completed, user authenticated) |
| `DEBUG` | Internal state helpful for debugging (not in production by default) |
| `TRACE` | Very verbose (SQL, HTTP headers) — local only |

Default prod level: `INFO`. Override per package in `application.yml`:
```yaml
logging:
  level:
    com.alphapaysa: INFO
    org.springframework.security: WARN
    org.hibernate.SQL: DEBUG   # only in local profile
```

---

## What to log

Business events (INFO):
```java
log.info("Payment created reference={} amount={} currency={}", ref, amount, currency);
log.info("Transfer approved from={} to={} amount={}", from, to, amount);
log.info("User authenticated subject={}", jwt.getSubject());
```

External calls (INFO with duration):
```java
long start = System.currentTimeMillis();
var response = externalClient.call(request);
log.info("External call completed service={} duration_ms={}", "payment-gateway", System.currentTimeMillis() - start);
```

Errors (ERROR with exception):
```java
log.error("Database write failed entity={} id={}", entity, id, exception);
// The exception as final arg → stack trace in JSON under "stack_trace"
```

---

## What NOT to log

- Passwords, secrets, API keys
- Card numbers (PAN), CVV, bank account numbers
- JWT tokens or session tokens
- Full request/response bodies containing PII
- Saudi National IDs or passport numbers

---

## Log in tests

Tests use `test` profile. Logging is INFO level by default. To reduce noise:
```yaml
# application-test.yml
logging:
  level:
    org.flywaydb: WARN
    org.testcontainers: WARN
    com.github.dockerjava: WARN
```

---

## Log analysis (JSON with jq)

```bash
# All errors in the last run
docker logs alphapay-bootstrap 2>&1 | jq 'select(.level=="ERROR")'

# Trace a specific correlation ID
docker logs alphapay-bootstrap 2>&1 | jq 'select(.correlationId=="abc-123")'

# Slow operations (if you log duration_ms)
docker logs alphapay-bootstrap 2>&1 | jq 'select(.duration_ms > 500)'

# GCP Cloud Logging
gcloud logging read 'resource.type="cloud_run_revision" jsonPayload.level="ERROR"' \
  --project=alphapay-dev-001 --format=json | jq '.[] | .jsonPayload'
```
