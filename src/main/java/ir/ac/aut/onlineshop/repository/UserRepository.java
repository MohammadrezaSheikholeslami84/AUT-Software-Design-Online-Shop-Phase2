package ir.ac.aut.onlineshop.repository;

import ir.ac.aut.onlineshop.model.User;
import java.util.Optional;

/** Access to user accounts. Shared rules: see {@code package-info}. */
public interface UserRepository {
    /**
     * Used by: US02-US07, US15-US36 (session checks), US04 (completing recovery).
     * Input: a user ID. Returns the user, or empty when no user has that ID.
     * Throws DataAccessException when the lookup cannot complete.
     */
    Optional<User> findById(String userId);

    /**
     * Used by: US01 registration, US06 profile update (email uniqueness).
     * Input: an email; surrounding spaces and letter case are ignored.
     * Returns the user registered with it, or empty when none is.
     * Throws DataAccessException when the lookup cannot complete.
     */
    Optional<User> findByEmail(String email);

    /**
     * Used by: US01 registration, US06 profile update (phone uniqueness).
     * Input: a phone number; surrounding spaces are ignored.
     * Returns the user registered with it, or empty when none is.
     * Throws DataAccessException when the lookup cannot complete.
     */
    Optional<User> findByPhone(String phone);

    /**
     * Used by: US02 login, US04 starting recovery.
     * Input: text that is either an email (case-insensitive) or a phone number.
     * Returns the first registered user whose email or phone matches, or empty.
     * Throws DataAccessException when the lookup cannot complete.
     */
    Optional<User> findByContact(String emailOrPhone);

    /**
     * Used by: US01 registration, US04 recovery, US06 profile, US07 addresses.
     * Input: a non-null user. After it returns, findById and the contact lookups
     * observe the saved state. Throws DataAccessException when the write fails.
     */
    void save(User user);
}
