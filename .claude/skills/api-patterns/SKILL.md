# API Design Patterns

**When to use:** Designing REST endpoints, reviewing controllers, OpenAPI docs, error responses, pagination, versioning.

---

## HTTP verb semantics

| Verb | Idempotent | Safe | Use for |
|---|---|---|---|
| GET | Yes | Yes | Read single or collection |
| POST | No | No | Create resource, non-idempotent actions |
| PUT | Yes | No | Full update / upsert |
| PATCH | No | No | Partial update |
| DELETE | Yes | No | Remove resource |

**Never** use GET for state changes or POST for idempotent retrieval.

---

## URL conventions

```
GET    /v1/payments           → list (paginated)
POST   /v1/payments           → create
GET    /v1/payments/{id}      → get one
PUT    /v1/payments/{id}      → full replace
PATCH  /v1/payments/{id}      → partial update
DELETE /v1/payments/{id}      → delete

# Nested resource
GET    /v1/payments/{id}/line-items
POST   /v1/payments/{id}/line-items

# Actions (use nouns for resources, verbs only for actions without a natural resource):
POST   /v1/payments/{id}/confirm
POST   /v1/payments/{id}/refund
POST   /v1/payments/{id}/cancel
```

**Rules:**
- Always version: `/v1/`, `/v2/`
- Lowercase, kebab-case paths
- Plural nouns for collections
- No trailing slashes

---

## HTTP status codes

| Code | When |
|---|---|
| 200 OK | Successful GET, PUT, PATCH |
| 201 Created | Successful POST that creates a resource |
| 204 No Content | Successful DELETE; PUT/PATCH with no response body |
| 400 Bad Request | Validation error, malformed request |
| 401 Unauthorized | Missing or invalid JWT |
| 403 Forbidden | Valid JWT but insufficient permissions |
| 404 Not Found | Resource doesn't exist |
| 409 Conflict | Duplicate unique key, optimistic lock conflict |
| 422 Unprocessable Entity | Semantic error (valid JSON, invalid business rules) |
| 500 Internal Server Error | Unexpected server failure |

**Anti-pattern:** returning 200 with an error body — always use proper status codes.

---

## Error response format

`ApiError` record (already exists in `api/error/`):

```json
{
  "code": "VALIDATION_ERROR",
  "message": "Request validation failed",
  "correlationId": "a1b2c3d4-e5f6-...",
  "timestamp": "2025-01-01T12:00:00Z",
  "path": "/v1/payments",
  "errors": [
    { "field": "amount", "message": "must be positive" }
  ]
}
```

Machine-readable `code` values: `VALIDATION_ERROR`, `BAD_REQUEST`, `NOT_FOUND`, `CONFLICT`, `FORBIDDEN`, `INTERNAL_ERROR`.

Never expose stack traces, SQL errors, or internal class names in error responses.

---

## Pagination

```java
@GetMapping
public Page<PaymentResponse> list(
    @PageableDefault(size = 20, sort = "createdAt", direction = DESC) Pageable pageable
) {
    return service.findAll(pageable);
}
```

Response shape (Spring's `Page`):
```json
{
  "content": [...],
  "page": {
    "size": 20,
    "number": 0,
    "totalElements": 150,
    "totalPages": 8
  }
}
```

**Always paginate** collections — never return unbounded lists.

---

## Filtering and sorting

```java
@GetMapping
public Page<PaymentResponse> list(
    @RequestParam(required = false) PaymentStatus status,
    @RequestParam(required = false) @DateTimeFormat(iso = DATE_TIME) Instant from,
    @RequestParam(required = false) @DateTimeFormat(iso = DATE_TIME) Instant to,
    Pageable pageable
) { ... }
```

---

## OpenAPI / SpringDoc

Annotations for richer Swagger UI docs:

```java
@Operation(summary = "Create payment", description = "Initiates a new payment in PENDING status")
@ApiResponse(responseCode = "201", description = "Payment created")
@ApiResponse(responseCode = "400", description = "Validation error",
    content = @Content(schema = @Schema(implementation = ApiError.class)))
@PostMapping
public ResponseEntity<PaymentResponse> create(@RequestBody @Valid PaymentRequest req) { ... }
```

OpenAPI JSON: `/api-docs`
Swagger UI: `/swagger`

Both are `permitAll()` in `SecurityConfig` — do not add auth to docs in dev.

---

## Idempotency (FinTech critical)

For payment creation and mutations, support an idempotency key:

```java
@PostMapping
public ResponseEntity<PaymentResponse> create(
    @RequestHeader("Idempotency-Key") @NotBlank String idempotencyKey,
    @RequestBody @Valid PaymentRequest req
) {
    return service.createIdempotent(idempotencyKey, req);
}
```

Store the idempotency key + response. On duplicate key: return the original response with `200` (not `201`), do not re-process.

---

## Backward compatibility

**Non-breaking changes (safe):**
- Adding optional request fields
- Adding response fields
- Adding new endpoints
- Deprecating (but keeping) old endpoints

**Breaking changes (need new version):**
- Removing or renaming fields
- Changing field types
- Changing status codes
- Removing endpoints

Deprecation pattern:
```java
@Deprecated(since = "v2")
@GetMapping("/v1/payments/{id}")
public PaymentResponse getV1(@PathVariable Long id) {
    return toV1Response(service.findById(id));  // delegate to v2 logic
}
```

---

## API review checklist

- [ ] Correct HTTP verb for the operation
- [ ] URL is plural noun, versioned, kebab-case
- [ ] Request validated with `@Valid`
- [ ] Response is a DTO/record — never a JPA entity
- [ ] All collections are paginated
- [ ] Correct status codes (201 for create, 204 for delete)
- [ ] Error responses use `ApiError` format
- [ ] No stack traces in error responses
- [ ] Idempotency key for payment mutation endpoints
- [ ] OpenAPI annotations for new endpoints
