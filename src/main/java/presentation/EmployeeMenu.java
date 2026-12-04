package presentation;

import exception.NotFoundException;
import exception.ValidationException;
import model.*;
import service.AccountService;
import service.NoteService;
import service.TransactionService;

import java.math.BigDecimal;
import java.time.Instant;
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
            +"\n9. View activity logs by id\n10. View activity logs by action type\n11. View activity logs by time\n12. Logout");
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
                        view(u);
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
                            view(u);
                            long withdrawId = in.readLong("Enter the BankAccount ID to withdraw from: ");
                            long depositId = in.readLong("Enter the BankAccount ID to deposit to: ");
                            BigDecimal amount = in.readBigDecimal("Enter the amount to transfer: ");
                            String note =  in.readString("Enter a note to explain the reason for wire transfer: ");
                            String tagsInput = in.readString("Enter tags (comma-separated): ");
                            List<String> tags = Arrays.stream(tagsInput.split(","))
                                    .map(String::trim)
                                    .filter(tag -> !tag.isEmpty())
                                    .distinct()
                                    .toList();
                            transactions.wireTransfer(u, withdrawId, depositId, amount, note, tags);
                            System.out.println(amount + " has been successfully transfered from " +  withdrawId + " to " + depositId);
                        }catch(NumberFormatException e){
                            System.out.println(e.getMessage());
                        }
                    }
                    case 4 -> {
                        view(u);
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
                        view(u);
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
                        view(u);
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
                        view(u);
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
                        view(u);
                        long bankId = in.readLong("Enter the BankAccount ID: ");
                        for(ActivityLog log : noteService.getActivityForAccount(u,bankId)){
                            System.out.println(log);
                        }
                    }
                    case 10 ->{
                        String type = in.readString("Enter action type: ");
                        ActivityLog.ActionType at = ActivityLog.ActionType.valueOf(type);
                        if(noteService.getActivity(u, at).isEmpty()){
                            System.out.println("No such activity log exists for this action type.");
                        }else{
                            for(ActivityLog log : noteService.getActivity(u,at)){
                                System.out.println(log);
                            }
                        }
                    }
                    case 11 -> {
                        try{
                            Instant start = Instant.parse(in.readString("Enter start date. Format is 'YYYY-MM-DD + T + HH:MM:SS + Z'. i.e. 2003-11-02T12:05:02Z\n"));
                            Instant end = Instant.parse(in.readString("Enter start date. Format is 'YYYY-MM-DD + T + HH:MM:SS + Z'. i.e. 2003-11-02T12:05:02Z\n"));
                            if(noteService.getActivity(u, start, end).isEmpty()){
                                System.out.println("No such activity log exists for this time period.");
                            }else{
                                for(ActivityLog log : noteService.getActivity(u,start,end)){
                                    System.out.println(log);
                                }
                            }
                        }catch(ValidationException e){
                            System.out.println("Not a valid input.");
                        }
                    }
                    case 12 -> loggedIn = false;
                    default -> System.out.println("Invalid option.");
                }
            } catch (RuntimeException e) {
                System.out.println("Error: " + e.getMessage());
            }
        }
    }
    private void view(User user){
        for(BankAccount ba : accountService.getAllAccounts(user).value()){
            ba.view();
        }
    }
}
