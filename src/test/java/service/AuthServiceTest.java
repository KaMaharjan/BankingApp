package service;

import dao.UserDAO;
import exception.AuthException;
import exception.NotFoundException;
import model.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.stubbing.Answer;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    private static final String PASSWORD = "s3cret-Pass";
    private static final String BAD_LOGIN = "Invalid username or password, please try again.";

    @Mock private UserDAO userDAO;

    private AuthService service;

    @BeforeEach
    void setUp() {
        service = new AuthService(userDAO);
    }

    private static User user(long id, String username, String passwordHash, User.Type type) {
        return new User(id, new User.Name(username, "Test"), new User.Credentials(username, passwordHash), type);
    }

    // mimics the DAO returning the saved row with its generated id
    private static Answer<User> saveWithId(long id) {
        return inv -> {
            User u = inv.getArgument(0);
            return new User(id, u.name(), u.credentials(), u.type());
        };
    }

    /** Registers through the service and returns the user exactly as it was handed to the DAO. */
    private User registerAndCapture(String username, String password) {
        when(userDAO.findByUsername(username)).thenReturn(Optional.empty());
        doAnswer(saveWithId(1)).when(userDAO).create(any());

        service.registerCustomer("Alice", "Smith", username, password);

        ArgumentCaptor<User> saved = ArgumentCaptor.forClass(User.class);
        verify(userDAO, atLeastOnce()).create(saved.capture());
        return saved.getValue();
    }


    @Nested
    class RegisterCustomer {

        @Test
        void createsCustomerWithGivenDetails() {
            when(userDAO.findByUsername("alice")).thenReturn(Optional.empty());
            when(userDAO.create(any())).thenAnswer(saveWithId(7));

            User created = service.registerCustomer("Alice", "Smith", "alice", PASSWORD);

            assertEquals(7, created.id(), "should return the saved user with its generated id");
            assertEquals(User.Type.CUSTOMER, created.type());
            assertEquals("Alice", created.name().firstName());
            assertEquals("Smith", created.name().lastName());
            assertEquals("alice", created.credentials().username());
            ArgumentCaptor<User> sent = ArgumentCaptor.forClass(User.class);
            verify(userDAO).create(sent.capture());
            assertEquals(0, sent.getValue().id());
        }

        @Test
        void storesSaltedHashNotPlaintext() {
            String stored = registerAndCapture("alice", PASSWORD).credentials().password();

            assertNotEquals(PASSWORD, stored);
            assertFalse(stored.contains(PASSWORD));
            assertEquals(2, stored.split(":").length, "expected salt:hash format");
        }

        @Test
        void samePasswordHashesDifferentlyEachTime() {
            String first = registerAndCapture("alice", PASSWORD).credentials().password();
            String second = registerAndCapture("bob", PASSWORD).credentials().password();

            assertNotEquals(first, second, "each hash should use its own random salt");
        }

        @Test
        void rejectsTakenUsernameWithoutCreating() {
            when(userDAO.findByUsername("alice"))
                    .thenReturn(Optional.of(user(1, "alice", "hash", User.Type.CUSTOMER)));

            AuthException e = assertThrows(AuthException.class,
                    () -> service.registerCustomer("Alice", "Smith", "alice", PASSWORD));

            assertEquals("User already exists", e.getMessage());
            verify(userDAO, never()).create(any());
        }

        @Test
        void rejectsWhenDaoCreateFails() {
            when(userDAO.findByUsername("alice")).thenReturn(Optional.empty());
            when(userDAO.create(any())).thenReturn(null);

            assertThrows(AuthException.class, () -> service.registerCustomer("Alice", "Smith", "alice", PASSWORD));
        }
    }


    @Nested
    class Login {

        private User stored;

        @BeforeEach
        void registerAlice() {
            User saved = registerAndCapture("alice", PASSWORD);
            stored = new User(1, saved.name(), saved.credentials(), saved.type());
        }

        @Test
        void succeedsWithCorrectPassword() {
            when(userDAO.findByUsername("alice")).thenReturn(Optional.of(stored));

            assertEquals(stored, service.login("alice", PASSWORD));
        }

        @Test
        void rejectsWrongPassword() {
            when(userDAO.findByUsername("alice")).thenReturn(Optional.of(stored));

            AuthException e = assertThrows(AuthException.class, () -> service.login("alice", "wrong"));
            assertEquals(BAD_LOGIN, e.getMessage());
        }

        @Test
        void passwordIsCaseSensitive() {
            when(userDAO.findByUsername("alice")).thenReturn(Optional.of(stored));

            assertThrows(AuthException.class, () -> service.login("alice", PASSWORD.toUpperCase()));
        }

        @Test
        void unknownUsernameGetsSameMessageAsWrongPassword() {
            when(userDAO.findByUsername("nobody")).thenReturn(Optional.empty());

            // same message, so the error does not reveal which usernames exist
            AuthException e = assertThrows(AuthException.class, () -> service.login("nobody", PASSWORD));
            assertEquals(BAD_LOGIN, e.getMessage());
        }

        @Test
        void rejectsMalformedStoredHash() {
            when(userDAO.findByUsername("legacy"))
                    .thenReturn(Optional.of(user(2, "legacy", "not-a-salted-hash", User.Type.CUSTOMER)));

            assertThrows(AuthException.class, () -> service.login("legacy", PASSWORD));
        }

        @Test
        void reportsLookupFailure() {
            RuntimeException cause = new RuntimeException("connection refused");
            when(userDAO.findByUsername("alice")).thenThrow(cause);

            Throwable e = assertThrows(Throwable.class, () -> service.login("alice", PASSWORD));
            assertEquals("User lookup failed, please try again.", e.getMessage());
            assertSame(cause, e.getCause());
        }
    }


    @Nested
    class RequireUser {

        @Test
        void rejectsNullUser() {
            AuthException e = assertThrows(AuthException.class, () -> service.requireUser(null));
            assertEquals("You must be logged in", e.getMessage());
            verifyNoInteractions(userDAO);
        }

        @Test
        void returnsFreshCopyLookedUpById() {
            User session = user(1, "old-name", "hash", User.Type.CUSTOMER);
            User current = user(1, "new-name", "hash", User.Type.CUSTOMER);
            when(userDAO.findById(1)).thenReturn(Optional.of(current));

            // a username change mid-session must not lock the user out
            assertEquals(current, service.requireUser(session));
            verify(userDAO, never()).findByUsername(any());
        }

        @Test
        void throwsNotFoundForDeletedUser() {
            when(userDAO.findById(1)).thenReturn(Optional.empty());

            assertThrows(NotFoundException.class,
                    () -> service.requireUser(user(1, "alice", "hash", User.Type.CUSTOMER)));
        }

        @Test
        void reportsLookupFailure() {
            when(userDAO.findById(1)).thenThrow(new RuntimeException("connection refused"));

            Throwable e = assertThrows(Throwable.class,
                    () -> service.requireUser(user(1, "alice", "hash", User.Type.CUSTOMER)));
            assertEquals("User lookup failed, please try again.", e.getMessage());
        }
    }


    @Nested
    class RoleChecks {

        private final User customer = user(1, "alice", "hash", User.Type.CUSTOMER);
        private final User employee = user(2, "emp", "hash", User.Type.EMPLOYEE);

        @Test
        void requireEmployeeAcceptsEmployee() {
            when(userDAO.findById(2)).thenReturn(Optional.of(employee));

            assertEquals(employee, service.requireEmployee(employee));
        }

        @Test
        void requireEmployeeRejectsCustomer() {
            when(userDAO.findById(1)).thenReturn(Optional.of(customer));

            AuthException e = assertThrows(AuthException.class, () -> service.requireEmployee(customer));
            assertEquals("User's role is not an employee", e.getMessage());
        }

        @Test
        void requireEmployeeRejectsNull() {
            assertThrows(AuthException.class, () -> service.requireEmployee(null));
        }

        @Test
        void requireCustomerAcceptsCustomer() {
            when(userDAO.findById(1)).thenReturn(Optional.of(customer));

            assertEquals(customer, service.requireCustomer(customer));
        }

        @Test
        void requireCustomerRejectsEmployee() {
            when(userDAO.findById(2)).thenReturn(Optional.of(employee));

            AuthException e = assertThrows(AuthException.class, () -> service.requireCustomer(employee));
            assertEquals("User's role is not a customer", e.getMessage());
        }

        @Test
        void requireCustomerRejectsNull() {
            assertThrows(AuthException.class, () -> service.requireCustomer(null));
        }

        @Test
        void roleComesFromDatabaseNotCaller() {
            // a customer's User object altered to claim EMPLOYEE must not pass the employee check
            User forged = user(1, "alice", "hash", User.Type.EMPLOYEE);
            when(userDAO.findById(1)).thenReturn(Optional.of(customer));

            assertThrows(AuthException.class, () -> service.requireEmployee(forged));
        }
    }
}
