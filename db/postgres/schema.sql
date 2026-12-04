-- Dev reset: drops everything, including the old customer/employee tables
DROP TABLE IF EXISTS activity_log, account_transaction, bank_account,
    customer, employee, users CASCADE;

CREATE TABLE users (
                       id         BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
                       first_name VARCHAR(100) NOT NULL,
                       last_name  VARCHAR(100) NOT NULL,
                       username   VARCHAR(100) NOT NULL UNIQUE,
                       password   VARCHAR(255) NOT NULL,
                       type       VARCHAR(20)  NOT NULL,

                       CONSTRAINT chk_user_type CHECK (type IN ('CUSTOMER', 'EMPLOYEE'))
);

CREATE TABLE bank_account (
                              id           BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
                              user_id      BIGINT        NOT NULL,
                              balance      NUMERIC(19,2) NOT NULL DEFAULT 0.00,
                              account_type VARCHAR(20)   NOT NULL,
                              status       VARCHAR(20)   NOT NULL DEFAULT 'ACTIVE',

                              CONSTRAINT fk_bank_account_user FOREIGN KEY (user_id) REFERENCES users(id),
                              CONSTRAINT chk_account_type     CHECK (account_type IN ('CHECKING', 'SAVINGS')),
                              CONSTRAINT chk_account_status   CHECK (status IN ('ACTIVE', 'FROZEN', 'CLOSED')),
                              CONSTRAINT chk_account_balance  CHECK (balance >= 0)
);

CREATE TABLE account_transaction (
                                     id            BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
                                     account_id    BIGINT        NOT NULL,
                                     amount        NUMERIC(19,2) NOT NULL,
                                     type          VARCHAR(20)   NOT NULL,
                                     balance_after NUMERIC(19,2) NOT NULL,
                                     created_at    TIMESTAMPTZ   NOT NULL DEFAULT now(),

                                     CONSTRAINT fk_transaction_account FOREIGN KEY (account_id) REFERENCES bank_account(id),
                                     CONSTRAINT chk_transaction_type   CHECK (type IN ('WITHDRAW', 'DEPOSIT')),
                                     CONSTRAINT chk_transaction_amount CHECK (amount > 0)
);

-- Guessed from: new ActivityLog(null, employeeId, action, accountId, customerId, Instant.now(), details)
CREATE TABLE activity_log (
                              id          BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
                              employee_id BIGINT      NOT NULL,
                              action_type VARCHAR(50) NOT NULL,
                              account_id  BIGINT,
                              customer_id BIGINT,
                              created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
                              details     TEXT,

                              CONSTRAINT fk_log_employee FOREIGN KEY (employee_id) REFERENCES users(id),
                              CONSTRAINT fk_log_account  FOREIGN KEY (account_id)  REFERENCES bank_account(id),
                              CONSTRAINT fk_log_customer FOREIGN KEY (customer_id) REFERENCES users(id)
);

CREATE INDEX idx_bank_account_user  ON bank_account(user_id);
CREATE INDEX idx_transaction_acct   ON account_transaction(account_id, created_at DESC);
CREATE INDEX idx_activity_log_acct  ON activity_log(account_id);