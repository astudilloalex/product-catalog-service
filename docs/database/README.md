# Database contract

PostgreSQL 18 or newer with native `uuidv7()`, 16 application tables, plus Flyway's technical schema history.
The checked-in DBML mirrors the agreed model recorded in PC-02 and the linked
online diagram. SQL is authoritative for check constraints, expression indexes
and partial indexes that DBML cannot fully represent.

Run `./gradlew test build` for database-independent checks. Run
`./gradlew integrationTest` with Docker to migrate an isolated PostgreSQL 19
database and check the resulting schema, UUIDv7 identifiers and company
isolation. Expected: successful build and all assertions passing.

The empty PC-01 placeholder is replaced before the first deployment. Do not
edit this V1 after deployment; use subsequent versioned migrations instead.
All timestamps and actors are application-managed. External company identifiers
are supplied by the caller and are never foreign keys to another service.
For assigned persistence identifiers, use a reactive `SELECT uuidv7()` within
the persistence transaction; never generate UUIDv4 identifiers.
