# Bank App

A console-based banking application. Features standard functionality for customers, such as account transactions, and bank-wide management actions for employees.

---

## The application purpose

- Console-based banking app that serves two roles: customers managing their own accounts, and employees performing bank-wide management.
- Uses a polyglot persistence design: PostgreSQL for core banking records and MongoDB for flexible, document-style data (account notes and activity logs).
- Built in a layered architecture (models → DAOs → services → console presentation) so storage details stay out of the business logic.

---

## Features (customer and employee)

- **Customers:** register and log in, open checking/savings accounts, deposit, withdraw, transfer between their accounts, view transaction history (filterable by date range or type), and close accounts.
- **Employees:** look up customers and accounts, freeze/unfreeze accounts, perform wire transfers, and create, search (by tags), update, and delete account notes.
- **Auditing:** employee actions (wire transfers, freezes/unfreezes, note creation, account views) are recorded as activity logs that can be queried by account, employee, action type, or time range.

---

## Technologies used

---

## Project architecture

---

## PostgreSQL database design (with schema or ER diagram)

---

## MongoDB database design (collections, sample documents, indexes)

- **`accountNotes`** collection: `_id` (client-generated UUID string), `bankAccountId`, `authorId`, `note`, `timestamp`, optional `transactionId`, and `tags` (non-empty, unique string array); indexed on `{ tags: 1 }` and `{ bankAccountId: 1, timestamp: -1 }`.
- **`activityLogs`** collection: `_id` (UUID string), `employeeId`, `actionType` (enum: `WIRE_TRANSFER`, `ACCOUNT_FREEZE`, `ACCOUNT_UNFREEZE`, `NOTE_CREATE`, `ACCOUNT_VIEW`), optional `bankAccountId` / `customerId`, `timestamp`, and `details`; indexed on account, customer, and employee (each with `timestamp: -1`) plus `timestamp` alone.
- Both collections are created by `db/mongo/01_init.js` with strict `$jsonSchema` validators (`validationAction: "error"`), so malformed documents are rejected at the database. *(Sample documents TODO.)*

---

## Note tag format rules and the suggested tags your application offers

- Every note must carry at least one tag, and tags on a single note must be unique (enforced by the `accountNotes` schema validator).
- Tags are stored as normalized strings so tag searches (match-any via `$in`, match-all via `$all`) behave consistently; the exact normalization rules (e.g. casing, allowed characters) are still to be finalized in `NoteService`.
- The list of suggested tags offered to employees is not yet defined. *(TODO)*

---

## Why each type of data is stored in the database it is

---

## How cross-database references and consistency are handled

- MongoDB documents reference PostgreSQL rows by numeric ID (`bankAccountId`, `authorId`/`employeeId`, `customerId`, `transactionId`); there are no cross-database foreign keys, so referential checks happen in the service layer.
- Mongo document IDs are generated client-side as UUIDs, keeping models free of database-specific (BSON) types; Postgres writes run inside a `TransactionRunner` so multi-step money movements commit or roll back together.
- If a Postgres operation succeeds but the follow-up Mongo activity-log write fails, the service returns a `Result` record carrying the committed value plus warning messages, rather than failing the whole operation.

---

## Configuration process

- Copy `.env.example` to `.env` and set `PG_DB`, `PG_USER`, `PG_PASSWORD`, `MONGO_ROOT_USER`, `MONGO_ROOT_PASSWORD`, and `MONGO_DB`; `docker-compose.yml` reads these to start both databases.
- The application reads the same values from environment variables at runtime, plus `PG_PORT` (required) and optionally `MONGO_PORT` (default `27017`) or a full `MONGO_URI` override.
- `DatabaseConfig` wires up both connections and all DAOs at startup and closes them on exit; missing variables raise an `IllegalStateException` with a configuration message.

---

## How employee accounts are created or seeded

---

## Setup and run instructions (including starting both databases)

---

## Test instructions

- Tests use JUnit 5 (Jupiter) via Gradle and run with `./gradlew test` (`gradlew.bat test` on Windows).
- No test sources exist yet under `src/test/java`. *(TODO)*
- Tests that touch the DAOs will need both databases running and the environment variables from **Configuration process** set.

---

## DAO implementation

---

## Known limitations

- Most service-layer methods (`AccountService`, `TransactionService`, `NoteService`) are still stubs, and the console presentation layer is not yet implemented.
- DAOs do not yet wrap connection/infrastructure failures in `DataAccessException`, and cross-database consistency is best-effort (no distributed transaction between PostgreSQL and MongoDB).
- A single shared JDBC connection is used instead of a connection pool.
