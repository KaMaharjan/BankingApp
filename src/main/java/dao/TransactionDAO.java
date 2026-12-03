package dao;

import model.Transaction;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface TransactionDAO {
    Transaction create(Transaction transaction);
    Optional<Transaction> findById(long id);
    List<Transaction> findByAccountId(long id);
    List<Transaction> filter(Instant start, Instant endD); // date range
    List<Transaction> filter(Transaction.Type type); // withdraw or deposit
}
