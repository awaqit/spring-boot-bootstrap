Create the next Flyway migration file for alphapay-bootstrap.

Migration description: $ARGUMENTS

## What to do

1. **Find the next version number:**
   - List all files in `src/main/resources/db/migration/`
   - Find the highest `Vn__` prefix number
   - Next migration is `V{n+1}`

2. **Create the file:**
   - Path: `src/main/resources/db/migration/V{n+1}__{snake_case_description}.sql`
   - Use the $ARGUMENTS value as the description (convert to snake_case)

3. **Write the SQL** based on what the user described. Follow these rules:
   - `CREATE TABLE` — always include `id BIGSERIAL PRIMARY KEY`, `created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()`
   - Foreign keys — always add an index on the FK column
   - `ALTER TABLE` — `ADD COLUMN` only (never drop or rename in the same migration as other changes)
   - Never use `DROP`, `TRUNCATE`, or data-modifying DML in schema migrations
   - PostgreSQL 16 syntax — use `TIMESTAMPTZ`, `BIGSERIAL`, `TEXT` (not `VARCHAR(255)` unless there's a real constraint)

4. **Remind the user:**
   - Never modify this file once committed — always create a new migration for corrections
   - Flyway runs automatically on startup; test with `./gradlew test` (Testcontainers spins up a real Postgres)

## Example output

```sql
-- V3__create_payments_table.sql
CREATE TABLE payments (
    id          BIGSERIAL PRIMARY KEY,
    reference   TEXT        NOT NULL UNIQUE,
    amount      NUMERIC(19,4) NOT NULL,
    currency    CHAR(3)     NOT NULL,
    status      TEXT        NOT NULL,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_payments_status ON payments(status);
```
