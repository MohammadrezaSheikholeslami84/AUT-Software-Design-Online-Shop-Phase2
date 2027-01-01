package ir.ac.aut.onlineshop.repository;

import ir.ac.aut.onlineshop.model.Session;
import java.util.List;
import java.util.Optional;

/** Access to login sessions. Shared rules: see {@code package-info}. */
public interface SessionRepository {
    /**
     * Used by: every authenticated use case (US03-US07, US15-US36).
     * Input: a session token. Returns the session, active or not, or empty when the
     * token was never issued. Throws DataAccessException when the lookup cannot complete.
     */
    Optional<Session> findByToken(String token);

    /**
     * Used by: US04 completing recovery (revoking every session of the account).
     * Input: a user ID. Returns all sessions of that user, or an empty list.
     * Throws DataAccessException when the lookup cannot complete.
     */
    List<Session> findByUserId(String userId);

    /**
     * Used by: US02 login, US03 logout, US04 recovery.
     * Input: a non-null session. After it returns, findByToken observes its state.
     * Throws DataAccessException when the write fails.
     */
    void save(Session session);
}
