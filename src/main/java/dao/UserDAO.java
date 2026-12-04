package dao;

import model.User;

import java.util.List;
import java.util.Optional;

public interface UserDAO {
    User create(User e);
    Optional<User> findById(long id);
    Optional<User> findByUsername(String username);
    List<User> findAll();
    void update(User employee);
    void delete(User employee);
}
