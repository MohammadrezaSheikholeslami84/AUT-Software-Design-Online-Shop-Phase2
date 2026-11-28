package ir.ac.aut.onlineshop.service;

import ir.ac.aut.onlineshop.model.DomainException;
import ir.ac.aut.onlineshop.model.Session;
import ir.ac.aut.onlineshop.model.User;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.Base64;

/** Manages backup codes, recovery authorization and session invalidation. */
final class RecoveryService {
    private static final Duration RECOVERY_VALIDITY = Duration.ofMinutes(15);
    private final InMemoryStore store;
    private final AccessControl access;
    private final PasswordHasher hasher;
    private final SecureRandom recoveryRandom = new SecureRandom();

    RecoveryService(InMemoryStore store, AccessControl access, PasswordHasher hasher) {
        this.store = store;
        this.access = access;
        this.hasher = hasher;
    }

    /**
     * REQUIRES: an authenticated account holder.
     * MODIFIES: the user's backup-code digest and pending recovery challenges.
     * EFFECTS: returns a new high-entropy backup code ONCE; only its digest is saved.
     */
    public String issueRecoveryCode(String sessionToken) {
        User user = access.requireAuthenticated(sessionToken);
        byte[] bytes = new byte[32];
        recoveryRandom.nextBytes(bytes);
        String code = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        user.setRecoveryCodeDigest(hasher.hash(code));
        store.recoveryChallenges.values().removeIf(challenge ->
                challenge.userId().equals(user.id()));
        return code;
    }

    /**
     * REQUIRES: a registered contact AND its previously issued backup code.
     * EFFECTS: returns a time-limited authorization only after ownership proof.
     */
    public String startRecovery(String registeredContact, String recoveryCode) {
        if (registeredContact == null || registeredContact.isBlank()
                || recoveryCode == null || recoveryCode.isBlank()) {
            throw new DomainException("Invalid recovery credentials");
        }
        User user = store.users.values().stream()
                .filter(candidate -> ContactDirectory.matches(candidate, registeredContact))
                .findFirst().orElse(null);
        if (user == null || !user.isActive()
                || !user.matchesRecoveryCode(recoveryCode, hasher::verify)) {
            throw new DomainException("Invalid recovery credentials");
        }
        String token = store.nextId();
        store.recoveryChallenges.put(token, new RecoveryChallenge(token, user.id(),
                store.clock.instant().plus(RECOVERY_VALIDITY)));
        return token;
    }

    public void completeRecovery(String token, String newPassword) {
        RecoveryChallenge challenge = store.recoveryChallenges.get(token);
        if (challenge == null || !store.clock.instant().isBefore(challenge.expiresAt())) {
            throw new DomainException("Recovery authorization is invalid or expired");
        }
        String digest = hasher.hash(newPassword);
        User user = store.users.get(challenge.userId());
        user.setPasswordDigest(digest);
        user.clearRecoveryCodeDigest();
        store.recoveryChallenges.values().removeIf(current ->
                current.userId().equals(challenge.userId()));
        // Invalidate all active sessions after a password reset.
        for (Session session : store.sessions.values()) {
            if (session.userId().equals(challenge.userId())) {
                session.invalidate();
            }
        }
    }

}
