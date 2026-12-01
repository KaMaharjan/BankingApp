package model;

import java.math.BigDecimal;
import java.util.List;
import java.util.ArrayList;

public class BankAccount {
    public enum Type {
        CHECKING, SAVINGS
    }
    public enum Status {
        ACTIVE, FROZEN, CLOSED
    }
    public final Type type;
    public Status status;

    private final Customer customer;
    private final long id;
    private BigDecimal balance;
    private List<Transaction> transactionHistory;

    public BankAccount(Customer customer, long id, String type,  BigDecimal balance, Status status) {
        this.customer = customer;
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

    public Customer getCustomer() { return customer; }

    public long getId() { return id; }

    public BigDecimal getBalance() { return balance; }

    public void setBalance(BigDecimal balance) { this.balance = balance; }

    public List<Transaction> getTransactionHistory() { return transactionHistory; }

    public void deposit(BigDecimal money, BankAccount target){
        target.setBalance(target.getBalance().add(money));
    }
    public void withdraw(BigDecimal money, BankAccount target){
        if((target.getBalance().subtract(money)).compareTo(new BigDecimal("0")) < 0){ // implement overdraft prevention
            // do something, print/error?
            return;
        }
        target.setBalance(target.getBalance().subtract(money));
    }
    public void transfer(BankAccount source, BankAccount target, BigDecimal amount){
        withdraw(amount, source);
        deposit(amount, target);
    }
}