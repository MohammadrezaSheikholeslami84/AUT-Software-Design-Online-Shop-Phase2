package ir.ac.aut.onlineshop.repository.memory;

import ir.ac.aut.onlineshop.model.RecoveryChallenge;
import ir.ac.aut.onlineshop.repository.RecoveryChallengeRepository;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/** Recovery challenges keyed by token. */
public final class InMemoryRecoveryChallengeRepository implements RecoveryChallengeRepository {
    private final Map<String, RecoveryChallenge> challenges = new LinkedHashMap<>();

    @Override
    public Optional<RecoveryChallenge> findByToken(String token) {
        return Optional.ofNullable(token == null ? null : challenges.get(token));
    }

    @Override
    public void save(RecoveryChallenge challenge) {
        Objects.requireNonNull(challenge, "challenge");
        challenges.put(challenge.token(), challenge);
    }

    @Override
    public void deleteByUserId(String userId) {
        challenges.values().removeIf(challenge -> challenge.userId().equals(userId));
    }
}
