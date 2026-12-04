package presentation;

import exception.NotFoundException;
import exception.ValidationException;
import model.*;
import service.AccountService;
import service.NoteService;
import service.TransactionService;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class EmployeeMenu {
    private final ConsoleInput in;
    private final Session session;
    private final AccountService accountService;
    private final TransactionService transactions;
    private final NoteService noteService;

    // constructor
    public EmployeeMenu(ConsoleInput in, Session session, AccountService accountService,  TransactionService transactions, NoteService noteService) {
        this.in = in;
        this.session = session;
        this.accountService = accountService;
        this.transactions = transactions;
        this.noteService = noteService;
    }
    public void run() {
        boolean loggedIn = true;
        User u = session.getCurrentUser();
        while (loggedIn) {
            System.out.println("1. Look up customers\n2. Look up accounts\n3. Wire transfer funds\n4. Freeze an account"
            +"\n5. Unfreeze an account\n6. Create account note\n7. View account notes\n8. Search notes by tag"
            +"\n9. View activity logs\n10. Logout");
            try {
                switch (in.readInt("Choose: ")) {
                    case 1 -> {
                        String username = in.readString("Enter the username to lookup: ");
                        try {
                            User customer = accountService.findCustomer(u, username);
                            System.out.println(customer);
                        }catch(ValidationException | NotFoundException e){
                            System.out.println(e.getMessage());
                        }
                    }
                    case 2 -> {
                        long id = in.readLong("Enter the id to lookup: ");
                        try{
                            BankAccount ba = accountService.getAccount(u, id).value();
                            System.out.println(ba.toString());
                        }catch(NotFoundException e){
                            System.out.println(e.getMessage());
                        }
                    }
                    case 3 -> {
                        try {
                            long withdrawId = in.readLong("Enter the BankAccount ID to withdraw from: ");
                            long depositId = in.readLong("Enter the BankAccount ID to deposit to: ");
                            BigDecimal amount = in.readBigDecimal("Enter the amount to transfer: ");
                            transactions.transfer(u, withdrawId, depositId, amount);
                            System.out.println(amount + " has been successfully transfered from " +  withdrawId + " to " + depositId);
                        }catch(NumberFormatException e){
                            System.out.println(e.getMessage());
                        }
                    }
                    case 4 -> {
                        long bankId = in.readLong("Enter the BankAccount ID to freeze: ");
                        String note =  in.readString("Enter a note to explain the reason for freezing: ");
                        String tagsInput = in.readString("Enter tags (comma-separated): ");
                        List<String> tags = Arrays.stream(tagsInput.split(","))
                                .map(String::trim)
                                .filter(tag -> !tag.isEmpty())
                                .distinct()
                                .toList();
                        try{
                            accountService.freezeAccount(u, bankId, note, tags);
                            System.out.println("BankAccount " + bankId + " has been frozen.");
                        }catch(ValidationException e){
                            System.out.println(e.getMessage());
                        }
                    }
                    case 5 -> {
                        long bankId = in.readLong("Enter the BankAccount ID to unfreeze: ");
                        String note =  in.readString("Enter a note to explain the reason for unfreezing: ");
                        String tagsInput = in.readString("Enter tags (comma-separated): ");
                        List<String> tags = Arrays.stream(tagsInput.split(","))
                                .map(String::trim)
                                .filter(tag -> !tag.isEmpty())
                                .distinct()
                                .toList();
                        try{
                            accountService.unfreezeAccount(u, bankId, note, tags);
                            System.out.println("BankAccount " + bankId + " has been unfrozen.");
                        }catch(ValidationException e){
                            System.out.println(e.getMessage());
                        }
                    }
                    case 6 -> {
                        long bankId = in.readLong("Enter the BankAccount ID: ");
                        String text =  in.readString("Enter note: ");
                        String tagsInput = in.readString("Enter tags (comma-separated): ");
                        List<String> tags = Arrays.stream(tagsInput.split(","))
                                .map(String::trim)
                                .filter(tag -> !tag.isEmpty())
                                .distinct()
                                .toList();
                        noteService.createNote(u,bankId,text, null, tags);
                    }
                    case 7 -> {
                        long bankId = in.readLong("Enter the BankAccount ID: ");
                        for(NoteThread note : noteService.getNoteThreads(u, bankId)) {
                            System.out.println(note);
                        }
                    }
                    case 8 -> {
                        String tag = in.readString("Enter tag: ");
                        List<String> tags = new ArrayList<>();
                        tags.add(tag);
                        for(AccountNote note : noteService.searchByTags(u, false, tags)){
                            System.out.println(note);
                        }
                    }
                    case 9 -> {
                        long bankId = in.readLong("Enter the BankAccount ID: ");
                        for(ActivityLog log : noteService.getActivityForAccount(u,bankId)){
                            System.out.println(log);
                        }
                    }
                    case 10 -> loggedIn = false;
                    default -> System.out.println("Invalid option.");
                }
            } catch (RuntimeException e) {
                System.out.println("Error: " + e.getMessage());
            }
        }
    }
}
