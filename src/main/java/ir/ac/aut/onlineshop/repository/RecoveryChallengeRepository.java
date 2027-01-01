package ir.ac.aut.onlineshop.repository;

import ir.ac.aut.onlineshop.model.RecoveryChallenge;
import java.util.Optional;

/** Access to pending password-recovery authorizations. Shared rules: see {@code package-info}. */
public interface RecoveryChallengeRepository {
    /**
     * Used by: US04 completing recovery.
     * Input: an authorization token. Returns the challenge, expired or not, or empty when it
     * does not exist or was removed. Throws DataAccessException when the lookup cannot complete.
     */
    Optional<RecoveryChallenge> findByToken(String token);

    /**
     * Used by: US04 starting recovery.
     * Input: a non-null challenge. After it returns, findByToken finds it.
     * Throws DataAccessException when the write fails.
     */
    void save(RecoveryChallenge challenge);

    /**
     * Used by: US04 issuing a new recovery code and completing recovery.
     * Input: a user ID. After it returns, no challenge of that user can be found;
     * a user with no challenges is not an error. Throws DataAccessException when it fails.
     */
    void deleteByUserId(String userId);
}
