# Code Review

**When to use:** "review this code", "check this PR", before merging any feature.

---

## Review output format

Structure your review as:

```
## Critical (must fix before merge)
- ...

## Important (should fix)
- ...

## Minor (nice to have)
- ...

## Good practices observed
- ...
```

---

## 1. Security

```java
// BAD — SQL injection risk
String sql = "SELECT * FROM payments WHERE ref = '" + ref + "'";

// GOOD — parameterized
@Query("SELECT p FROM Payment p WHERE p.reference = :ref")
Optional<Payment> findByRef(@Param("ref") String ref);
```

```java
// BAD — exposes internal detail
log.error("DB error: " + e.getMessage());   // stack trace in logs
return ResponseEntity.status(500).body(e.getMessage());  // internals in response

// GOOD
log.error("Payment lookup failed ref={}", ref, e);
return new ApiError("INTERNAL_ERROR", "An unexpected error occurred", ...);
```

Checklist:
- [ ] No secrets, tokens, PAN data, passwords in logs or responses
- [ ] No SQL/JPQL built from string concatenation
- [ ] No stack traces in API responses
- [ ] Proper HTTP status codes (no 200 with error body)
- [ ] All new endpoints have correct `SecurityConfig` rules

---

## 2. Data integrity

```java
// BAD — floating point for money
double amount = 100.50;

// GOOD
BigDecimal amount = new BigDecimal("100.50");
```

```java
// BAD — no status transition validation
payment.setStatus(COMPLETED);

// GOOD
if (!payment.getStatus().canTransitionTo(COMPLETED)) {
    throw new IllegalStateException("Invalid transition");
}
payment.setStatus(COMPLETED);
```

Checklist:
- [ ] `BigDecimal` for all monetary values
- [ ] Payment status transitions validated
- [ ] `@Version` on mutable financial entities
- [ ] No raw entity returned from controllers

---

## 3. JPA and transactions

```java
// BAD — N+1 query
payments.forEach(p -> p.getLineItems().size());

// GOOD
@Query("SELECT p FROM Payment p JOIN FETCH p.lineItems WHERE p.status = :status")
List<Payment> findWithLineItems(PaymentStatus status);
```

```java
// BAD — transaction missing on write method
public void updateStatus(Long id, PaymentStatus status) { ... }

// GOOD
@Transactional
public void updateStatus(Long id, PaymentStatus status) { ... }
```

Checklist:
- [ ] No N+1 queries (check Hibernate SQL logs in `DEBUG`)
- [ ] `@Transactional` on all write methods
- [ ] `@Transactional(readOnly = true)` at service class level
- [ ] `FetchType.LAZY` default; no `EAGER` without justification

---

## 4. Exception handling

```java
// BAD — swallowed exception
try {
    processPayment();
} catch (Exception e) {
    // do nothing
}

// BAD — too broad
} catch (Exception e) {
    log.error("error");  // no context, no rethrow
}

// GOOD
} catch (PaymentGatewayException e) {
    log.error("Payment gateway call failed ref={} gateway={}", ref, gateway, e);
    throw new ServiceUnavailableException("Payment gateway unavailable", e);
}
```

Checklist:
- [ ] No empty catch blocks
- [ ] Exceptions logged with context (not just message)
- [ ] Exceptions either rethrown or properly handled
- [ ] `GlobalExceptionHandler` used for HTTP mapping — no `try/catch` in controllers

---

## 5. Test coverage

Checklist:
- [ ] New endpoint has at least: happy path, unauthenticated (401), validation failure (400)
- [ ] New service method has: happy path, not found / empty case
- [ ] New repository query has a `@DataJpaTest` verifying it
- [ ] `./gradlew check` passes (JaCoCo gate)

---

## 6. Flyway migrations

Checklist:
- [ ] New migration file with next sequential version: `V{n+1}__description.sql`
- [ ] No modification to existing migration files
- [ ] `TIMESTAMPTZ` for timestamps, `NUMERIC(19,4)` for amounts
- [ ] Indexes added for all FK columns and frequently-queried fields
- [ ] Migration is reversible (or irreversibility is documented)

---

## 7. CI/CD impact

Checklist:
- [ ] `./gradlew check` passes locally before push
- [ ] No new secrets added to config files — use Secret Manager
- [ ] No committed `.env`, `*.key`, `*.pem` files
- [ ] Image builds without warnings (`./gradlew jibDockerBuild`)
- [ ] No direct commits to `main` — always PR

---

## Common anti-patterns to flag

| Anti-pattern | Problem | Fix |
|---|---|---|
| `double` / `float` for money | Precision errors | `BigDecimal` |
| Unbounded `findAll()` | OOM on large tables | Add `Pageable` |
| Entity returned from controller | Couples API to DB | Map to DTO record |
| `Optional.get()` without check | NPE | `.orElseThrow()` |
| Hardcoded credentials | Security risk | Secret Manager |
| Missing `@Transactional` on write | Data corruption risk | Add annotation |
| `System.out.println` | Lost in production | Use `log.info()` |
| `CascadeType.ALL` on `@ManyToOne` | Accidental deletions | Remove or scope carefully |
