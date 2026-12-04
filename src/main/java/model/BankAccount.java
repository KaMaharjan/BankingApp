package model;

import java.math.BigDecimal;
import java.util.List;
import java.util.ArrayList;
import java.util.Locale;

public class BankAccount {
    public enum Type {
        CHECKING, SAVINGS
    }
    public enum Status {
        ACTIVE, FROZEN, CLOSED
    }
    public final Type type;
    public Status status;

    private final User user;
    private final long id;
    private BigDecimal balance;
    private List<Transaction> transactionHistory;

    public BankAccount(User user, long id, String type,  BigDecimal balance, Status status) {
        this.user = user;
        this.id = id;
        this.type = switch (type.toLowerCase()) {
            case "checking" -> Type.CHECKING;
            case "savings" -> Type.SAVINGS;
            default ->
                    throw new IllegalArgumentException("account %s is not valid: should be either 'checking' or 'savings'");
        };
        this.status = status;
        this.balance = balance;
        transactionHistory = new ArrayList<>();
    }

    public User getUser() { return user; }

    public long getId() { return id; }

    public BigDecimal getBalance() { return balance; }

    public void setBalance(BigDecimal balance) { this.balance = balance; }
    @Override
    public String toString() {
        return "Account ID: " + id + " | Type: " + type + " | Status: " + status + " | Balance: " + balance;
    }

    public void view(){
        System.out.println("Account ID: " + id + " | " + status + " | " + getUser().name().firstName() + " " + getUser().name().lastName());
    }
}