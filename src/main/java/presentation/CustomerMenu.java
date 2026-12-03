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
            System.out.println("1. View accounts\n2. Open account\n3. Deposit\n4. Withdraw\n"
                    + "5. Transaction history\n6. Logout");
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
                            accounts.openAccount(user, BankAccount.Type.valueOf(type));
                        }catch (Exception e){
                            System.out.println("Enter checking or savings only.");
                        }
                    }
                    case 3 -> {
                        try{
                            long accountID = pickAccountId(user);
                            accounts.getActiveAccount(user, accountID); // change id to have them choose bank account
                            BigDecimal amount = in.readBigDecimal("Enter amount to deposit: ");
                            transactions.deposit(user, user.id(), amount);
                            System.out.println("Account deposited successfully.");
                        }catch (Exception e){
                            System.out.println("Account is either frozen or closed.");
                        }
                    }
                    case 4 -> {
                        try{
                            long accountID = pickAccountId(user);
                            accounts.getActiveAccount(user, accountID); // change id to have them choose bank account
                            BigDecimal amount = in.readBigDecimal("Enter amount to withdraw: ");
                            transactions.withdraw(user, user.id(), amount);
                            System.out.println("Account withdrawn successfully.");
                        }catch (Exception e){
                            System.out.println("Account is either frozen or closed.");
                        }
                    }
                    case 5 -> {transactions.getHistory(user, user.id());} // actually display it
                    case 6 -> loggedIn = false;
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