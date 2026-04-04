# FinTech Patterns

**When to use:** Payment processing, idempotency, audit trails, monetary amounts, compliance, transaction safety.

---

## Monetary amounts — non-negotiable rules

```java
// CORRECT
BigDecimal amount = new BigDecimal("100.50");
BigDecimal fee = amount.multiply(new BigDecimal("0.015")).setScale(4, RoundingMode.HALF_EVEN);
BigDecimal total = amount.add(fee);

// WRONG — never use double/float for money
double amount = 100.50;  // precision errors

// Comparison
amount.compareTo(BigDecimal.ZERO) > 0   // CORRECT
amount > 0                              // WRONG (boxed type)
amount.equals(BigDecimal.ZERO)          // WRONG (equals considers scale: 0 ≠ 0.00)
```

Database: `NUMERIC(19, 4)` — supports up to 999 trillion with 4 decimal places.
Currency: always store as ISO 4217 3-letter code (`SAR`, `USD`, `EUR`) in a `CHAR(3)` column.

---

## Payment status machine

Define a clear, explicit state machine. Never allow arbitrary status transitions:

```java
public enum PaymentStatus {
    PENDING, PROCESSING, COMPLETED, FAILED, REFUNDED, CANCELLED;

    private static final Map<PaymentStatus, Set<PaymentStatus>> TRANSITIONS = Map.of(
        PENDING,    Set.of(PROCESSING, CANCELLED),
        PROCESSING, Set.of(COMPLETED, FAILED),
        COMPLETED,  Set.of(REFUNDED),
        FAILED,     Set.of(),
        REFUNDED,   Set.of(),
        CANCELLED,  Set.of()
    );

    public boolean canTransitionTo(PaymentStatus next) {
        return TRANSITIONS.getOrDefault(this, Set.of()).contains(next);
    }
}
```

Validate before persisting:
```java
if (!payment.getStatus().canTransitionTo(newStatus)) {
    throw new IllegalStateException(
        "Cannot transition from " + payment.getStatus() + " to " + newStatus);
}
```

---

## Idempotency

All payment mutations MUST support idempotency keys to prevent double-processing:

```java
@Entity
@Table(name = "idempotency_keys",
    uniqueConstraints = @UniqueConstraint(columnNames = {"key_value", "operation"}))
public class IdempotencyRecord {
    @Id @GeneratedValue(strategy = IDENTITY) private Long id;
    @Column(name = "key_value", nullable = false) private String keyValue;
    @Column(name = "operation", nullable = false) private String operation;
    @Column(name = "response_body", columnDefinition = "TEXT") private String responseBody;
    @Column(name = "status_code") private Integer statusCode;
    @Column(name = "created_at", updatable = false) private Instant createdAt;
}
```

Service logic:
```java
@Transactional
public PaymentResponse createPayment(String idempotencyKey, PaymentRequest req) {
    return idempotencyService.executeOnce(idempotencyKey, "CREATE_PAYMENT", () -> {
        var payment = buildPayment(req);
        return toResponse(paymentRepository.save(payment));
    });
}
```

---

## Audit trail

Every financial transaction must have an immutable audit trail:

```java
@Entity
@Table(name = "audit_events")
@Builder
public class AuditEvent {
    @Id @GeneratedValue(strategy = IDENTITY) private Long id;
    @Column(nullable = false) private String entityType;      // "PAYMENT"
    @Column(nullable = false) private String entityId;        // payment reference
    @Column(nullable = false) private String action;          // "CREATED", "STATUS_CHANGED"
    @Column(nullable = false) private String actorSubject;    // JWT subject
    @Column(columnDefinition = "JSONB") private String before; // previous state as JSON
    @Column(columnDefinition = "JSONB") private String after;  // new state as JSON
    @Column(nullable = false, updatable = false) private Instant occurredAt;
}
```

Use Spring Events to decouple audit from business logic:
```java
// In service after save:
eventPublisher.publishEvent(new PaymentCreatedEvent(this, payment, jwt.getSubject()));

// Listener:
@EventListener
@Async   // non-blocking
@Transactional(propagation = REQUIRES_NEW)  // separate TX from the payment TX
public void on(PaymentCreatedEvent event) {
    auditRepository.save(AuditEvent.builder()
        .entityType("PAYMENT")
        .entityId(event.payment().getReference())
        .action("CREATED")
        .actorSubject(event.actorSubject())
        .after(toJson(event.payment()))
        .occurredAt(Instant.now())
        .build());
}
```

---

## Concurrency safety

Use optimistic locking on payment entities:

```java
@Version
@Column(nullable = false)
private Long version;
```

Handle conflicts at the controller/service boundary:
```java
@ExceptionHandler(ObjectOptimisticLockingFailureException.class)
@ResponseStatus(HttpStatus.CONFLICT)
public ApiError handleOptimisticLock(ObjectOptimisticLockingFailureException ex,
                                     HttpServletRequest req) {
    return new ApiError("CONFLICT", "Resource was modified by another request",
        MDC.get("correlationId"), Instant.now(), req.getRequestURI());
}
```

---

## Data masking in logs and responses

```java
public static String maskAccountNumber(String account) {
    if (account == null || account.length() < 8) return "****";
    return "*".repeat(account.length() - 4) + account.substring(account.length() - 4);
}

public static String maskCardPan(String pan) {
    if (pan == null || pan.length() < 4) return "****";
    return pan.substring(0, 6) + "******" + pan.substring(pan.length() - 4);
}
```

Never log raw PAN, CVV, IBAN, national IDs, or passwords.

---

## Flyway migration rules for financial data

- Always use `TIMESTAMPTZ` (timezone-aware) for timestamps
- Never `DROP COLUMN` or `DROP TABLE` in a migration — add a new column and migrate data with a subsequent migration
- Add `NOT NULL` constraints with a DEFAULT first, backfill, then remove the DEFAULT
- Use DB transactions in migrations: wrap in `BEGIN; ... COMMIT;`
- Always add an index for columns used in WHERE/JOIN/ORDER BY clauses on large tables

---

## Saudi-specific considerations

- Default currency: `SAR` (Saudi Riyal)
- SAMA (Saudi Central Bank) compliance may require:
  - Transaction limits and velocity checks
  - Mandatory audit retention (typically 5–7 years)
  - Secure storage of transaction records
- VAT: 15% — store VAT separately from the base amount
- Working week: Sunday–Thursday in Saudi Arabia — factor into business day calculations
