package com.bajimandi.pjb.dao;

import com.bajimandi.pjb.model.User;

import java.util.List;
import java.util.Optional;

/**
 * Data Access Object interface for User entities.
 */
public interface UserDao {

    Optional<User> findById(Long id);

    Optional<User> findByUsername(String username);

    List<User> findAll();

    List<User> findAllActive();

    User save(User user);

    boolean update(User user);

    boolean updateLastLogin(Long userId);

    boolean changePassword(Long userId, String newPasswordHash);

    boolean softDelete(Long id);
}

