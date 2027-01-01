package ir.ac.aut.onlineshop.model;

import java.time.Instant;
import java.util.Objects;

/** One-time recovery authorization, retained only while the process runs. */
public record RecoveryChallenge(String token, String userId, Instant expiresAt) {
    public RecoveryChallenge {
        Objects.requireNonNull(token, "token");
        Objects.requireNonNull(userId, "userId");
        Objects.requireNonNull(expiresAt, "expiresAt");
    }
}
