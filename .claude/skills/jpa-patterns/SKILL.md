# JPA & Database Patterns

**When to use:** JPA entities, repositories, Flyway migrations, N+1 queries, fetch strategies, transaction issues.

---

## Stack

- Spring Data JPA + Hibernate
- PostgreSQL 16 (prod via Cloud SQL Unix socket, local via Docker)
- Flyway for schema migrations
- `ddl-auto: validate` — Hibernate validates schema but never modifies it

---

## Entity template

```java
@Entity
@Table(name = "payments")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Payment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "reference", nullable = false, unique = true, length = 64)
    private String reference;

    @Column(name = "amount", nullable = false, precision = 19, scale = 4)
    private BigDecimal amount;

    @Column(name = "currency", nullable = false, length = 3)
    private String currency;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private PaymentStatus status;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @PrePersist
    void prePersist() {
        createdAt = updatedAt = Instant.now();
    }

    @PreUpdate
    void preUpdate() {
        updatedAt = Instant.now();
    }
}
```

---

## Flyway migrations

**File location:** `src/main/resources/db/migration/`
**Naming:** `V{n}__{description}.sql` (double underscore, sequential)

```sql
-- V2__create_payments.sql
CREATE TABLE payments (
    id          BIGSERIAL PRIMARY KEY,
    reference   VARCHAR(64)    NOT NULL UNIQUE,
    amount      NUMERIC(19, 4) NOT NULL,
    currency    CHAR(3)        NOT NULL,
    status      VARCHAR(32)    NOT NULL,
    created_at  TIMESTAMPTZ    NOT NULL DEFAULT NOW(),
    updated_at  TIMESTAMPTZ    NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_payments_reference ON payments (reference);
CREATE INDEX idx_payments_status    ON payments (status);
```

**Rules:**
- NEVER modify an existing migration — always create a new one
- Use `TIMESTAMPTZ` (not `TIMESTAMP`) for all timestamps
- Use `NUMERIC(19,4)` for monetary amounts — never `FLOAT` or `DOUBLE`
- Add indexes for every foreign key and frequently-queried column
- Use `VARCHAR` with explicit length, not unbounded `TEXT` for short fields

---

## Repository patterns

```java
@Repository
public interface PaymentRepository extends JpaRepository<Payment, Long> {

    Optional<Payment> findByReference(String reference);

    List<Payment> findByStatus(PaymentStatus status);

    Page<Payment> findByStatusAndCreatedAtBetween(
        PaymentStatus status, Instant from, Instant to, Pageable pageable
    );

    boolean existsByReference(String reference);

    // Projection — avoid loading full entity when you only need a few fields
    @Query("SELECT p.id AS id, p.reference AS reference, p.status AS status FROM Payment p WHERE p.id = :id")
    Optional<PaymentSummary> findSummaryById(@Param("id") Long id);

    // Bulk update — use @Modifying for UPDATE/DELETE
    @Modifying
    @Query("UPDATE Payment p SET p.status = :status WHERE p.id IN :ids")
    int bulkUpdateStatus(@Param("ids") List<Long> ids, @Param("status") PaymentStatus status);
}

// Interface-based projection
public interface PaymentSummary {
    Long getId();
    String getReference();
    PaymentStatus getStatus();
}
```

---

## N+1 problem

**Symptom:** Hibernate logs many `SELECT` statements in a loop.

**Fix 1 — JOIN FETCH** (for small, bounded collections):
```java
@Query("SELECT p FROM Payment p JOIN FETCH p.lineItems WHERE p.id = :id")
Optional<Payment> findWithLineItems(@Param("id") Long id);
```

**Fix 2 — @EntityGraph** (declarative):
```java
@EntityGraph(attributePaths = {"lineItems", "payer"})
Optional<Payment> findById(Long id);
```

**Fix 3 — batch fetching** (global, add to `application.yml`):
```yaml
spring:
  jpa:
    properties:
      hibernate:
        default_batch_fetch_size: 50
```

---

## Fetch strategy rules

- Default ALL associations to `FetchType.LAZY` — including `@ManyToOne`
- Only use `EAGER` if you always need the association and it's a single entity (rare)
- Fix `LazyInitializationException` with JOIN FETCH or `@Transactional` on the calling service method — never with `EAGER`

---

## Transactions

```java
@Service
@Transactional(readOnly = true)  // class-level default for reads
public class PaymentServiceImpl implements PaymentService {

    @Transactional  // override for writes
    public Payment create(PaymentRequest req) { ... }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void auditLog(AuditEvent event) { ... }  // separate TX, always commits
}
```

**Pitfalls:**
- Self-invocation bypasses the proxy — extract to a separate bean if you need `@Transactional` from within the same class
- `@Async` runs in a new thread — transaction does not propagate; start a fresh one

---

## Optimistic locking (FinTech critical)

```java
@Version
@Column(name = "version", nullable = false)
private Long version;
```

Catch `OptimisticLockException` / `ObjectOptimisticLockingFailureException` in the service and retry or return a 409 Conflict to the caller. Never silently swallow it.

---

## Monetary amounts

- Store as `NUMERIC(19,4)` in Postgres
- Map to `BigDecimal` in Java — never `double` or `float`
- Always specify `RoundingMode` when dividing: `amount.divide(divisor, 4, RoundingMode.HALF_EVEN)`
- Use `BigDecimal.ZERO` for comparisons, not `== 0`

---

## Audit pattern

```java
@EntityListeners(AuditingEntityListener.class)
@MappedSuperclass
public abstract class Auditable {

    @CreatedDate
    @Column(updatable = false)
    private Instant createdAt;

    @LastModifiedDate
    private Instant updatedAt;

    @CreatedBy
    @Column(updatable = false)
    private String createdBy;

    @LastModifiedBy
    private String lastModifiedBy;
}
```

Enable with `@EnableJpaAuditing` and supply `AuditorAware<String>` bean that extracts the subject from the JWT.
