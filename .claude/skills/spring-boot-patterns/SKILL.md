# Spring Boot Patterns

**When to use:** Creating controllers, services, repositories; reviewing Spring Boot code; scaffolding new features.

---

## Project conventions

- **Base package:** `com.alphapaysa.alphapayBootstrap`
- **Package layout:** `domain/` (entities), `infrastructure/` (repos, filters, security, logging), `api/` (error types, exception handler), controllers at root
- **Build:** Gradle, Java 21, Spring Boot 3.4.2
- **No** Lombok removal — Lombok is used; use `@Data`, `@Builder`, `@RequiredArgsConstructor` freely

---

## Standard package structure for a new feature

```
com.alphapaysa.alphapayBootstrap/
  {Feature}Controller.java          ← REST controller (root package)
  domain/
    {Feature}.java                  ← JPA entity
  infrastructure/
    {Feature}Repository.java        ← JpaRepository
  api/
    error/
      ApiError.java                 ← shared (already exists)
      GlobalExceptionHandler.java   ← shared (already exists)
```

For larger features, add a service layer:
```
  {Feature}Service.java             ← interface
  infrastructure/
    {Feature}ServiceImpl.java       ← implementation
```

---

## REST Controller template

```java
@RestController
@RequestMapping("/v1/{features}")
@Validated
@RequiredArgsConstructor
public class FeatureController {

    private final FeatureService featureService;

    @GetMapping
    public Page<FeatureResponse> list(Pageable pageable) {
        return featureService.findAll(pageable);
    }

    @GetMapping("/{id}")
    public FeatureResponse get(@PathVariable Long id) {
        return featureService.findById(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public FeatureResponse create(@RequestBody @Valid FeatureRequest request) {
        return featureService.create(request);
    }

    @PutMapping("/{id}")
    public FeatureResponse update(@PathVariable Long id, @RequestBody @Valid FeatureRequest request) {
        return featureService.update(id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        featureService.delete(id);
    }
}
```

---

## DTO patterns

Use Java records with Bean Validation:

```java
public record FeatureRequest(
    @NotBlank String name,
    @NotNull @Positive BigDecimal amount,
    @Size(max = 500) String description
) {}

public record FeatureResponse(
    Long id,
    String name,
    BigDecimal amount,
    Instant createdAt
) {}
```

---

## Service layer

```java
public interface FeatureService {
    Page<FeatureResponse> findAll(Pageable pageable);
    FeatureResponse findById(Long id);
    FeatureResponse create(FeatureRequest request);
    FeatureResponse update(Long id, FeatureRequest request);
    void delete(Long id);
}

@Service
@Transactional(readOnly = true)   // default for all methods
@RequiredArgsConstructor
public class FeatureServiceImpl implements FeatureService {

    private final FeatureRepository repository;

    @Override
    public FeatureResponse findById(Long id) {
        return repository.findById(id)
            .map(this::toResponse)
            .orElseThrow(() -> new EntityNotFoundException("Feature not found: " + id));
    }

    @Override
    @Transactional   // override for writes
    public FeatureResponse create(FeatureRequest request) {
        var entity = Feature.builder()
            .name(request.name())
            .amount(request.amount())
            .build();
        return toResponse(repository.save(entity));
    }

    private FeatureResponse toResponse(Feature f) {
        return new FeatureResponse(f.getId(), f.getName(), f.getAmount(), f.getCreatedAt());
    }
}
```

---

## Configuration properties

```java
@ConfigurationProperties(prefix = "alphapay.feature")
@Validated
public record FeatureProperties(
    @NotNull Duration timeout,
    @Positive int maxRetries,
    @NotBlank String callbackUrl
) {}
```

Register in `application.yml`:
```yaml
alphapay:
  feature:
    timeout: 30s
    max-retries: 3
    callback-url: ${CALLBACK_URL}
```

Enable in main class or config: `@EnableConfigurationProperties(FeatureProperties.class)`

---

## Error handling (already wired — don't duplicate)

`GlobalExceptionHandler` covers:
- `MethodArgumentNotValidException` → 400
- `IllegalArgumentException` → 400
- `Exception` → 500

Add domain-specific exceptions that extend `RuntimeException` and handle them in `GlobalExceptionHandler`:

```java
@ResponseStatus(HttpStatus.NOT_FOUND)
public class ResourceNotFoundException extends RuntimeException {
    public ResourceNotFoundException(String message) { super(message); }
}
```

---

## Actuator / health

- Exposed endpoints: `health`, `info`, `metrics`, `prometheus`
- `/actuator/health` and `/ping` are permit-all (Cloud Run probes)
- Do not expose `env`, `configprops`, or `beans` in production

---

## Rules

- Always version public APIs: `/v1/`, `/v2/`
- Never return JPA entities from controllers — always map to a DTO/record
- Validate at controller boundary with `@Valid`; trust downstream
- Use `@Transactional(readOnly = true)` as class-level default on services
- Keep controllers thin — no business logic
