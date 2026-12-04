package presentation;

import java.math.BigDecimal;
import java.util.Scanner;

public class ConsoleInput {
    private final Scanner sc = new Scanner(System.in);

    public String readString(String prompt){
        while(true){
            System.out.print(prompt);
            String line = sc.nextLine().trim();
            if(!line.isEmpty()){
                return line;
            }
            System.out.print("Input can not be blank.");
        }
    }
    public int readInt(String prompt){
        while(true){
            System.out.print(prompt);
            try{
                return Integer.parseInt(sc.nextLine().trim());
            }catch (NumberFormatException e){
                System.out.print("Please enter a whole number.");
            }
        }
    }
    public long readLong(String prompt){
        while(true){
            System.out.print(prompt);
            try{
                return Long.parseLong(sc.nextLine().trim());
            }catch (NumberFormatException e){
                System.out.print("Please enter a whole number.");
            }
        }
    }
    public BigDecimal readBigDecimal(String prompt){
        while(true){
            System.out.print(prompt);
            try{
                BigDecimal bd = new BigDecimal(sc.nextLine().trim());
                if(bd.signum() <= 0){
                    System.out.print("Amount must be greater than zero.");
                }else if(bd.stripTrailingZeros().scale() > 2){
                    System.out.print("Amount can have at most 2 decimal places.");
                }else{
                    return bd.setScale(2);
                }
            }catch (NumberFormatException e){
                System.out.print("Please enter a valid amount.");
            }
        }
    }
}
