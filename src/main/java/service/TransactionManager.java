package service;

import java.util.function.Supplier;

/**
 * Runs a unit of work as a single database transaction: everything inside commits together or not at all.
 */
public interface TransactionManager {

    <T> T inTransaction(Supplier<T> task);

    default void inTransaction(Runnable task) {
        inTransaction(() -> { task.run(); return null; });
    }
}
