package presentation;

import model.User;

public class Session {
    private User currentUser;
    public void login(User user){this.currentUser = user;}
    public void logout() {this.currentUser = null;}
    public User getCurrentUser(){return currentUser;}
    public boolean isLoggedIn(){return currentUser != null;}
}
