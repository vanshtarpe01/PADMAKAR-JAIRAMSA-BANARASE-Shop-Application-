package com.bajimandi.pjb.dao;

import com.bajimandi.pjb.model.AppUser;

import java.util.Optional;

/**
 * Data Access Object interface for owner and administrative user accounts in `app_users`.
 */
public interface AppUserDAO {

    /**
     * Checks if at least one user account exists in `app_users`.
     *
     * @return true if an account exists; false if the table is empty.
     */
    boolean hasAnyUser();

    /**
     * Returns the total count of user accounts registered.
     *
     * @return count of users.
     */
    int getUserCount();

    /**
     * Finds a user by unique identifier.
     *
     * @param userId Primary key.
     * @return Optional containing the user if found.
     */
    Optional<AppUser> findById(Long userId);

    /**
     * Finds a user by unique username (case-insensitive or exact).
     *
     * @param username Account username.
     * @return Optional containing the user if found.
     */
    Optional<AppUser> findByUsername(String username);

    /**
     * Creates a new user record in `app_users`.
     *
     * @param user User to persist.
     * @return Persisted user with generated ID and timestamps.
     */
    AppUser create(AppUser user);

    /**
     * Updates the password hash for the specified user.
     *
     * @param userId          Target user ID.
     * @param newPasswordHash New secure bcrypt hash.
     * @return true if updated successfully; false otherwise.
     */
    boolean updatePassword(Long userId, String newPasswordHash);
}

