package model;

import java.math.BigDecimal;
import java.time.Instant;

public record Transaction(long id, long accountId, BigDecimal amount, Instant date, Type type, BigDecimal balance) {
    public enum Type{
        WITHDRAW,
        DEPOSIT
    }
    public Transaction(long accountId, BigDecimal amount, Instant date, Type type, BigDecimal balance) {
        this(0, accountId, amount, date, type, balance);
    }
}