package model;

import java.util.Objects;

public record User(long id, Name name, Credentials credentials, Type type) {
    public record Name(String firstName, String lastName) {}
    public record Credentials(String username, String password) {}

    public enum Type {
        CUSTOMER,
        EMPLOYEE
    }
    public User {
        Objects.requireNonNull(name);
        Objects.requireNonNull(credentials);
        Objects.requireNonNull(type);
    }
    public User(Name name, Credentials credentials, Type type) {
        this(0, name, credentials, type);
    }
}
