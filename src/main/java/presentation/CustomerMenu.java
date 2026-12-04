package presentation;

import exception.InvalidOperationException;
import model.BankAccount;
import model.User;
import service.AccountService;
import service.TransactionService;

import java.math.BigDecimal;
import java.util.List;

public class CustomerMenu {
    private final ConsoleInput in;
    private final Session session;
    private final AccountService accounts;
    private final TransactionService transactions;

    // constructor
    public CustomerMenu(ConsoleInput in, Session session, AccountService accounts,  TransactionService transactions) {
        this.in = in;
        this.session = session;
        this.accounts = accounts;
        this.transactions = transactions;
    }

    public void run() {
        boolean loggedIn = true;
        User user = session.getCurrentUser();
        while (loggedIn) {
            System.out.println("1. View accounts\n2. Open account\n3. Close account\n4. Deposit\n5. Withdraw\n"
                    + "6. Transfer\n7. Transaction history\n8. Logout");
            try {
                switch (in.readInt("Choose: ")) {
                    case 1 -> {
                        for(BankAccount ba : accounts.getAccounts(user)){
                            System.out.println(ba);
                        }
                    }
                    case 2 -> {
                        String type = in.readString("Checking or savings?: ");
                        try{
                            accounts.openAccount(user, BankAccount.Type.valueOf(type.toUpperCase()));
                        }catch (Exception e){
                            System.out.println(e.getMessage());
                        }
                    }
                    case 3 -> {
                        long bankId = in.readLong("Enter Bank Account ID to close: ");
                        try{
                            accounts.closeAccount(user, bankId);
                        }catch (Exception e){
                            System.out.println(e.getMessage());
                        }
                    }
                    case 4 -> {
                        try{
                            long accountID = pickAccountId(user);
                            accounts.getActiveAccount(user, accountID); // change id to have them choose bank account
                            BigDecimal amount = in.readBigDecimal("Enter amount to deposit: ");
                            transactions.deposit(user, user.id(), amount);
                            System.out.println("Account deposited successfully.");
                        }catch (Exception e){
                            System.out.println(e.getMessage());
                        }
                    }
                    case 5 -> {
                        try{
                            long accountID = pickAccountId(user);
                            accounts.getActiveAccount(user, accountID); // change id to have them choose bank account
                            BigDecimal amount = in.readBigDecimal("Enter amount to withdraw: ");
                            transactions.withdraw(user, user.id(), amount);
                            System.out.println("Account withdrawn successfully.");
                        }catch (Exception e){
                            System.out.println(e.getMessage());
                        }
                    }
                    case 6 -> {
                        long fromAccountId = in.readLong("Enter Bank Account ID to take money from: ");
                        long toAccountId = in.readLong("Enter Bank Account ID to take money to: ");
                        BigDecimal amount = in.readBigDecimal("Enter an amount to transfer: ");
                        try {
                            transactions.transfer(user, fromAccountId, toAccountId, amount);
                            System.out.println("Transfer from Account " +
                                    fromAccountId + " to Account " + toAccountId + " completed successfully.");
                        } catch (Exception e){
                            System.out.println(e.getMessage());
                        }
                    }
                    case 7 -> {
                        transactions.getHistory(user, user.id());
                    } // actually display it
                    case 8 -> loggedIn = false;
                    default -> System.out.println("Invalid option.");
                }
            } catch (RuntimeException e) {
                System.out.println("Error: " + e.getMessage());
            }
        }
    }

    private long pickAccountId(User user) {
        List<BankAccount> list = accounts.getAccounts(user);
        if (list.isEmpty()) {
            throw new InvalidOperationException("You don't have any accounts yet.");
        }
        for (int i = 0; i < list.size(); i++) {
            BankAccount a = list.get(i);
            System.out.println((i + 1) + ". " + a.type + " #" + a.getId() + " - balance " + a.getBalance());
        }
        while (true) {
            int choice = in.readInt("Select account: ");
            if (choice >= 1 && choice <= list.size()) {
                return list.get(choice - 1).getId();
            }
            System.out.println("Choose a number from the list.");
        }
    }
}