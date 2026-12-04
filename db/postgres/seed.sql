-- Dev reset: clears data but keeps the tables, and restarts ids at 1
TRUNCATE activity_log, account_transaction, bank_account, users RESTART IDENTITY CASCADE;

-- Users (passwords are plain text, see note below)
INSERT INTO users (first_name, last_name, username, password, type) VALUES
                ('Eve',   'Employee', 'employee1', '7PkPxeFny5kkuMNg7ePYLw==:Svlwi6WNYIqziAMt3VUvUQe5KHdmA5/up8IVpeWM81I=', 'EMPLOYEE'), -- test321
                ('Frank', 'Employee', 'employee2', 'wd/lJcP7YKiEBp56sUbjqg==:p0Dtnt7KiZQrz6HJcA49PFV9JgTcDxwEP3RDTcy2wiQ=', 'EMPLOYEE'), -- password123
                ('Alice', 'Anderson', 'alice',     'wd/lJcP7YKiEBp56sUbjqg==:p0Dtnt7KiZQrz6HJcA49PFV9JgTcDxwEP3RDTcy2wiQ=', 'CUSTOMER'),
                ('Bob',   'Brown',    'bob',       'wd/lJcP7YKiEBp56sUbjqg==:p0Dtnt7KiZQrz6HJcA49PFV9JgTcDxwEP3RDTcy2wiQ=', 'CUSTOMER'),
                ('Carol', 'Clark',    'carol',     'wd/lJcP7YKiEBp56sUbjqg==:p0Dtnt7KiZQrz6HJcA49PFV9JgTcDxwEP3RDTcy2wiQ=', 'CUSTOMER');

-- Accounts: covers ACTIVE, FROZEN and CLOSED, plus both account types
INSERT INTO bank_account (user_id, account_type, balance, status)
SELECT u.id, v.account_type, v.balance, v.status
FROM (VALUES
          ('alice', 'CHECKING', 1500.00, 'ACTIVE'),
          ('alice', 'SAVINGS',  5000.00, 'ACTIVE'),
          ('bob',   'CHECKING',  250.75, 'ACTIVE'),
          ('bob',   'SAVINGS',     0.00, 'CLOSED'),
          ('carol', 'CHECKING',  800.00, 'FROZEN')
     ) AS v(username, account_type, balance, status)
         JOIN users u ON u.username = v.username;

-- Transactions: each account's history ends at its current balance
INSERT INTO account_transaction (account_id, amount, type, balance_after, created_at)
SELECT a.id, v.amount, v.type, v.balance_after, v.created_at
FROM (VALUES
          ('alice', 'CHECKING', 2000.00, 'DEPOSIT',  2000.00, now() - interval '10 days'),
          ('alice', 'CHECKING',  500.00, 'WITHDRAW', 1500.00, now() - interval '7 days'),
          ('alice', 'SAVINGS',  5000.00, 'DEPOSIT',  5000.00, now() - interval '9 days'),
          ('bob',   'CHECKING',  300.00, 'DEPOSIT',   300.00, now() - interval '8 days'),
          ('bob',   'CHECKING',   49.25, 'WITHDRAW',  250.75, now() - interval '3 days'),
          ('bob',   'SAVINGS',   100.00, 'DEPOSIT',   100.00, now() - interval '6 days'),
          ('bob',   'SAVINGS',   100.00, 'WITHDRAW',    0.00, now() - interval '5 days'),
          ('carol', 'CHECKING',  800.00, 'DEPOSIT',   800.00, now() - interval '4 days')
     ) AS v(username, account_type, amount, type, balance_after, created_at)
         JOIN users u        ON u.username = v.username
         JOIN bank_account a ON a.user_id = u.id AND a.account_type = v.account_type;

-- Activity log (assumes my guessed column names)
INSERT INTO activity_log (employee_id, action_type, account_id, customer_id, created_at, details)
SELECT e.id, 'ACCOUNT_VIEW', NULL, NULL, now() - interval '2 days', 'Viewed all accounts'
FROM users e WHERE e.username = 'employee1';

INSERT INTO activity_log (employee_id, action_type, account_id, customer_id, created_at, details)
SELECT e.id, 'ACCOUNT_FREEZE', a.id, c.id, now() - interval '1 day',
       'Account ' || a.id || ' set to FROZEN'
FROM users e
         JOIN users c        ON c.username = 'carol'
         JOIN bank_account a ON a.user_id = c.id
WHERE e.username = 'employee1';
-- Dev reset: clears data but keeps the tables, and restarts ids at 1
TRUNCATE activity_log, account_transaction, bank_account, users RESTART IDENTITY CASCADE;

-- Users (passwords are plain text, see note below)
INSERT INTO users (first_name, last_name, username, password, type) VALUES
                                                                        ('Eve',   'Employee', 'employee1', 'wd/lJcP7YKiEBp56sUbjqg==:p0Dtnt7KiZQrz6HJcA49PFV9JgTcDxwEP3RDTcy2wiQ=', 'EMPLOYEE'),
                                                                        ('Frank', 'Employee', 'employee2', 'wd/lJcP7YKiEBp56sUbjqg==:p0Dtnt7KiZQrz6HJcA49PFV9JgTcDxwEP3RDTcy2wiQ=', 'EMPLOYEE'),
                                                                        ('Alice', 'Anderson', 'alice',     'wd/lJcP7YKiEBp56sUbjqg==:p0Dtnt7KiZQrz6HJcA49PFV9JgTcDxwEP3RDTcy2wiQ=', 'CUSTOMER'),
                                                                        ('Bob',   'Brown',    'bob',       '7PkPxeFny5kkuMNg7ePYLw==:Svlwi6WNYIqziAMt3VUvUQe5KHdmA5/up8IVpeWM81I=', 'CUSTOMER'),
                                                                        ('Carol', 'Clark',    'carol',     'wd/lJcP7YKiEBp56sUbjqg==:p0Dtnt7KiZQrz6HJcA49PFV9JgTcDxwEP3RDTcy2wiQ=', 'CUSTOMER');

-- wd/lJcP7YKiEBp56sUbjqg==:p0Dtnt7KiZQrz6HJcA49PFV9JgTcDxwEP3RDTcy2wiQ= --> password123
-- 7PkPxeFny5kkuMNg7ePYLw==:Svlwi6WNYIqziAMt3VUvUQe5KHdmA5/up8IVpeWM81I= --> test321

-- Accounts: covers ACTIVE, FROZEN and CLOSED, plus both account types
INSERT INTO bank_account (user_id, account_type, balance, status)
SELECT u.id, v.account_type, v.balance, v.status
FROM (VALUES
          ('alice', 'CHECKING', 1500.00, 'ACTIVE'),
          ('alice', 'SAVINGS',  5000.00, 'ACTIVE'),
          ('bob',   'CHECKING',  250.75, 'ACTIVE'),
          ('bob',   'SAVINGS',     0.00, 'CLOSED'),
          ('carol', 'CHECKING',  800.00, 'FROZEN')
     ) AS v(username, account_type, balance, status)
         JOIN users u ON u.username = v.username;

-- Transactions: each account's history ends at its current balance
INSERT INTO account_transaction (account_id, amount, type, balance_after, created_at)
SELECT a.id, v.amount, v.type, v.balance_after, v.created_at
FROM (VALUES
          ('alice', 'CHECKING', 2000.00, 'DEPOSIT',  2000.00, now() - interval '10 days'),
          ('alice', 'CHECKING',  500.00, 'WITHDRAW', 1500.00, now() - interval '7 days'),
          ('alice', 'SAVINGS',  5000.00, 'DEPOSIT',  5000.00, now() - interval '9 days'),
          ('bob',   'CHECKING',  300.00, 'DEPOSIT',   300.00, now() - interval '8 days'),
          ('bob',   'CHECKING',   49.25, 'WITHDRAW',  250.75, now() - interval '3 days'),
          ('bob',   'SAVINGS',   100.00, 'DEPOSIT',   100.00, now() - interval '6 days'),
          ('bob',   'SAVINGS',   100.00, 'WITHDRAW',    0.00, now() - interval '5 days'),
          ('carol', 'CHECKING',  800.00, 'DEPOSIT',   800.00, now() - interval '4 days')
     ) AS v(username, account_type, amount, type, balance_after, created_at)
         JOIN users u        ON u.username = v.username
         JOIN bank_account a ON a.user_id = u.id AND a.account_type = v.account_type;

-- Activity log (assumes my guessed column names)
INSERT INTO activity_log (employee_id, action_type, account_id, customer_id, created_at, details)
SELECT e.id, 'ACCOUNT_VIEW', NULL, NULL, now() - interval '2 days', 'Viewed all accounts'
FROM users e WHERE e.username = 'employee1';

INSERT INTO activity_log (employee_id, action_type, account_id, customer_id, created_at, details)
SELECT e.id, 'ACCOUNT_FREEZE', a.id, c.id, now() - interval '1 day',
       'Account ' || a.id || ' set to FROZEN'
FROM users e
         JOIN users c        ON c.username = 'carol'
         JOIN bank_account a ON a.user_id = c.id
WHERE e.username = 'employee1';