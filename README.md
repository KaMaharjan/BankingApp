# Bank App

A console-based banking app with two roles: customers who manage their own accounts and money, and employees who help customers, perform account operations and keep internal notes.
- PostgreSQL is the system of record for users, accounts, balances and transactions, and MongoDB holds employee-authored account notes (with tags) and activity logs.
- Built as layers (presentation → service → DAO → model, wired by a configuration layer). Services depend only on DAO interfaces, so business rules can be unit-tested without live databases.

---

## Features (customer and employee)

- **Customers:** register and log in (salted, hashed passwords), open checking or savings accounts, view accounts and balances, deposit, withdraw (no overdrafts), transfer to their own or another customer's active account as a single atomic operation, view history filtered by type or date range, and close zero-balance accounts. Frozen accounts show a "contact the bank" message.
- **Employees:** look up customers and accounts, wire money with a required note, freeze or unfreeze accounts with a required note, and write tagged notes, optionally linked to a transaction. Notes are append-only (fixes are saved as linked corrections) and can be searched by tag (match any or all, on one account or across all), author or date range. Employees can also list accounts with unresolved `suspicious-activity` flags.
- **Auditing:** wire transfers, freezes and unfreezes, note creation and account views are logged automatically. Logs can be filtered by account, employee, action type or date range, and customers can never see notes or logs.

---

## Technologies used

- **Programming Languages:** Java, SQL
- **Databases:** PostgreSQL, MongoDB
- **Development Tools:** IntelliJ IDEA, Git, GitHub, Docker
- **AI-Assisted Development:** ChatGPT, Claude

---

## Project architecture

- **config:** Database configuration and connections.
- **dao:** Database access and CRUD operations. Hosts Data Access Objects.
- **exception:** Custom exceptions for error handling.
- **model:** Application entities and data models.
- **presentation:** Console-based menus and user interaction, allocation of console input.
- **service:** Business logic, validation, and application operations.
---

## PostgreSQL database design (with schema or ER diagram)


erDiagram
    USERS ||--o{ BANK_ACCOUNT : owns
    USERS ||--o{ ACTIVITY_LOG : performs
    USERS o|--o{ ACTIVITY_LOG : "is associated with"
    BANK_ACCOUNT ||--o{ ACCOUNT_TRANSACTION : records
    BANK_ACCOUNT o|--o{ ACTIVITY_LOG : "is associated with"

    USERS {
        BIGINT id PK
        VARCHAR first_name
        VARCHAR last_name
        VARCHAR username UK
        VARCHAR password
        VARCHAR type
    }

    BANK_ACCOUNT {
        BIGINT id PK
        BIGINT user_id FK
        NUMERIC balance
        VARCHAR account_type
        VARCHAR status
    }

    ACCOUNT_TRANSACTION {
        BIGINT id PK
        BIGINT account_id FK
        NUMERIC amount
        VARCHAR type
        NUMERIC balance_after
        TIMESTAMPTZ created_at
    }

    ACTIVITY_LOG {
        BIGINT id PK
        BIGINT employee_id FK
        VARCHAR action_type
        BIGINT account_id FK
        BIGINT customer_id FK
        TIMESTAMPTZ created_at
        TEXT details
    }

---

## MongoDB database design (collections, sample documents, indexes)

- **`accountNotes`:** `_id` (client-generated UUID string), `bankAccountId`, `authorId`, `note`, `timestamp`, optional `transactionId`, `tags` (non-empty array of unique strings), and optional `correctsNoteId` (the `_id` of the note this one corrects). Indexes: multikey `{ tags: 1 }`, `{ bankAccountId: 1, timestamp: -1 }`, `{ authorId: 1, timestamp: -1 }`, and a partial index on `correctsNoteId` that only covers correction notes.
- **`activityLogs`:** `_id` (UUID string), `employeeId`, `actionType` (`WIRE_TRANSFER`, `ACCOUNT_FREEZE`, `ACCOUNT_UNFREEZE`, `NOTE_CREATE`, `ACCOUNT_VIEW`), optional `bankAccountId` and `customerId`, `timestamp`, and `details`. Indexes: `{ bankAccountId: 1, timestamp: -1 }`, `{ customerId: 1, timestamp: -1 }`, `{ employeeId: 1, timestamp: -1 }` and `{ timestamp: 1 }`. Logs are an audit trail, so the DAO has no update or delete.
- `db/mongo/01_init.js` creates both collections on the container's first start, with strict `$jsonSchema` validators (`validationAction: "error"`) and the indexes above. *(Sample documents TODO.)*

---

## Note tag format rules and the suggested tags your application offers

- `NoteService` normalizes tags before saving and before searching: it trims them, lowercases them, collapses runs of spaces, underscores or hyphens into a single hyphen, and strips leading and trailing hyphens (`" Customer_Request "` becomes `customer-request`). Duplicates are removed (first occurrence kept), blank tags are rejected, and every note needs at least one tag.
- Starter tags offered to employees: `general`, `suspicious-activity`, `customer-request`, `wire-transfer`, `identity-verified`, `fraud-review`, `account-frozen`, `account-unfrozen`, `large-deposit`, `large-withdrawal`, `customer-contact`, `address-change`, `complaint`, `follow-up-required`, `resolved`. Tags already in use (read from Mongo with `distinct`) are listed after them. If Mongo is unavailable, only the starter list is shown.
- Some tags are added automatically: `wire-transfer` on wire-transfer notes, and `account-frozen` / `account-unfrozen` on freeze and unfreeze notes. An account counts as having an open flag when its newest `suspicious-activity` note has no `resolved` note at or after it.

---

## Why each type of data is stored in the database it is
The application itself uses PostgreSQL and MongoDB to store different types of data depending on their structure and requirements.

- **PostgreSQL** stores structured, relational data that requires validation, consistency, and relationships between different records. This includes users, bank accounts, transactions, and activity logs, where they all store various degrees of important information that is shared between each other. This is aided with PostgreSQL having support for foreign keys, constraints, relational tables, and more.
- **MongoDB** stores data that is more flexible, such as account notes and activity logs and searches based around those. This database supports more flexible data organization, which is perfect for the notes and tag based searches used in these classes.

---

## How cross-database references and consistency are handled

- Mongo documents refer to PostgreSQL rows by numeric ID (`bankAccountId`, `authorId`/`employeeId`, `customerId`, `transactionId`). Mongo can't enforce foreign keys into Postgres, so the service layer checks that the account exists, and that a linked transaction belongs to that account, before a note is saved.
- PostgreSQL is the system of record. Money movement runs through `TransactionManager` (implemented by `TransactionRunner`), so each withdrawal and deposit pair commits or rolls back together, and Mongo writes only happen after the commit. A failed log or note write never undoes the banking operation. Instead it comes back as a warning in a `Result` (e.g. "The wire transfer completed, but the note could not be saved; please re-enter it.").
- To keep a wire from going through without its note, the note text and tags are validated before any money moves. Transaction rows don't record the employee, so the `WIRE_TRANSFER` activity log entry is the record of who made it. A plain note that fails to save, with no banking operation attached, throws `DataAccessException` so the employee can retry.

---

## Configuration process

- Copy `.env.example` to `.env` (gitignored) and set `PG_DB`, `PG_USER`, `PG_PASSWORD`, `MONGO_ROOT_USER`, `MONGO_ROOT_PASSWORD` and `MONGO_DB`. `docker-compose.yml` reads these values to start both databases.
- At runtime, `EnvConfig` reads real environment variables first and falls back to `.env` in the working directory. Optional settings: `PG_PORT` (default `5432`), `MONGO_PORT` (default `27017`), and `MONGO_URI` to override the generated Mongo connection string. Mongo credentials are URL-encoded automatically.
- `DatabaseConfig` opens both connections and builds the DAO implementations, `Main` wires them into the services, and everything closes when the app exits. Missing required values raise an `IllegalStateException` that names the variables to set.

---

## How employee accounts are created or seeded
- Employee accounts are created and seeded just like any other user class, that being created as a user in the schema and being seeded to insert into the user class. The differentiation here between employees and customers are the special tag (type) that determines whether the user is an employee or a customer.

---

## Setup and run instructions (including starting both databases)
- 1. Configure the variables in .env and in the Run Configuration. 
- 2. Start the databases via 'docker compose up -d'
- 3. Verify that the containers are running with 'docker compose ps' and view the container logs with 'docker compose logs'
- 4. Allow Gradle to synchronize the project dependencies and 
- 5. Once both databases are running, run the application titled Main.java
- 6. Once you are finished, close the databases using 'docker compose down -v,' which also deletes volumes and the persistent data.



MongoDB Connection String: (also use this for MongoDB Compass GUI)

`mongodb://<MONGO_ROOT_USER>:<MONGO_ROOT_PASSWORD>@localhost:27018/?authSource=admin&directConnection=true`

---

## Test instructions

- Run `./gradlew test` (`gradlew.bat test` on Windows). The suite uses JUnit 5 and Mockito, and Gradle loads Mockito's Java agent automatically.
- No live database is needed. Every DAO is mocked, and `TransactionServiceTest` uses a fake `TransactionManager`. Test classes live in `src/test/java/service/` (`AuthServiceTest`, `AccountServiceTest`, `TransactionServiceTest`, `NoteServiceTest`), with a nested class for each service method.
- Covered: role and ownership checks, input validation, frozen and closed accounts, insufficient funds, atomic transfers, tag normalization and search, note corrections, open suspicious flags, and Mongo note or log write failures after a successful Postgres operation.

---

## DAO implementation
- TThe banking application uses the Data Access Object (DAO) design pattern to separate database operations from business logic. This is reflected in the separation of PostgreSQL DAOs and MongoDB DAOs. Each DAO is responsible for interacting with its respective database and performing data insertion, updates, retrievals, and deletions.
- **PostgreSQL DAOs** handle structured banking and user data using JDBC (Java Database Connectivity) and prepared statements.
- **MongoDB DAOs** handle document-based account notes and related operations using the MongoDB Java Driver.
- Separating database operations from business logic improves application maintainability, makes database operations easier to manage and test, and reduces coupling between application layers.

---

## Known limitations

- The console menus are incomplete:
  - `Result` warnings, suggested tags, and the author, date and open-flag searches aren't shown.
  - Profile updates (US-03) aren't implemented.
