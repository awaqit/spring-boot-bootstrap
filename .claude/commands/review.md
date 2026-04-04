Review the current changes in alphapay-bootstrap against project conventions before pushing.

$ARGUMENTS

## What to check

Run `git diff HEAD` and `git status` to see all staged and unstaged changes, then review against each rule below. Report each finding as PASS, WARN, or FAIL.

### Package layout
- [ ] Entities and repositories are in `domain/` — not `infrastructure/`
- [ ] Services are in `domain/` — not `api/` or `infrastructure/`
- [ ] Controllers and DTOs are in `api/` — not at the root package
- [ ] `infrastructure/` contains only filters and security config

### Security
- [ ] No hardcoded secrets, passwords, or API keys anywhere
- [ ] No credentials in `application-local.yml` that mirror production values
- [ ] New public endpoints use `WebSecurityCustomizer.ignoring()` — not `permitAll()`
- [ ] No `@SuppressWarnings` hiding security issues

### Database
- [ ] No existing Flyway migration files were modified — only new `Vn__` files added
- [ ] New migrations use `TIMESTAMPTZ`, `BIGSERIAL`, `TEXT` (PostgreSQL 16 conventions)
- [ ] No `ddl-auto: create` or `ddl-auto: update` introduced

### API layer
- [ ] Controllers return DTOs — never JPA entities directly
- [ ] `@Valid` used on request bodies
- [ ] No try/catch in controllers — errors handled by `GlobalExceptionHandler`
- [ ] Money values use `BigDecimal` — not `double` or `float`
- [ ] Collection endpoints use `Pageable`

### Tests
- [ ] New controllers have a corresponding `@WebMvcTest` with `@Import(SecurityConfig.class)`
- [ ] New repositories have a corresponding `@DataJpaTest` with `@ServiceConnection`
- [ ] `@DisplayName` present on all new test methods
- [ ] New BDD scenarios added to `src/test/resources/features/` for new endpoints
- [ ] No `@DynamicPropertySource` — use `@ServiceConnection` instead

### CI / build
- [ ] `build.gradle` changes don't skip security scans or coverage gate
- [ ] No `.env`, `*.key`, `*.pem`, or `application-prod.yml` files staged

## Output format

List findings grouped by category. For any FAIL, include the file and line, explain the issue, and suggest the fix. End with a one-line summary: "Ready to push" or "Fix N issue(s) before pushing".
