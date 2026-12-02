package config.postgres;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.function.Supplier;

/**
 * Helper class to ensure that multi-step database transactions (such as wire transfers) enforce ACID principles
 */
public final class TransactionRunner {

    private final Connection connection;
    private boolean isActive = false;

    public TransactionRunner(Connection connection) {
        this.connection = connection;
    }

    public <T> T inTransaction(Supplier<T> task) throws RuntimeException, Error {
        // if this is an intermediate transaction step, do the task -- outer transaction will handle errors
        if (isActive)
            return task.get();

        // else
        try {
            connection.setAutoCommit(false);
        } catch (SQLException e) {
            throw new RuntimeException("Could not connect to the database.", e);
        }
        isActive = true;

        RuntimeException failure = null;
        try {
            T result = task.get();
            commit();
            return result;
        } catch (RuntimeException | Error e) {
            rollbackQuietly(e);
            if (e instanceof RuntimeException re) failure = re;
            throw e;
        } finally {
            isActive = false;
            restoreAutoCommit(failure);
        }
    }

    public void inTransaction(Runnable task) { // overloaded version for non-returning transactions
        inTransaction(() -> { task.run(); return null; } );
    }

    // helpers
    private void commit() {
        try {
            connection.commit();
        } catch (SQLException e) {
            throw new RuntimeException("Could not commit transaction.", e);
        }
    }

    private void rollbackQuietly(Throwable original) {
        try {
            connection.rollback();
        } catch (SQLException rollbackError) {
            original.addSuppressed(rollbackError);
        }
    }

    private void restoreAutoCommit(RuntimeException failure) {
        try {
            connection.setAutoCommit(true);
        } catch (SQLException e) {
            if (failure != null) {
                failure.addSuppressed(e);
            } else {
                throw new RuntimeException("Could not restore auto-commit.", e);
            }
        }
    }

}
