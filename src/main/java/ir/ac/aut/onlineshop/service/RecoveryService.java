package ir.ac.aut.onlineshop.service;

import ir.ac.aut.onlineshop.model.DomainException;
import ir.ac.aut.onlineshop.model.RecoveryChallenge;
import ir.ac.aut.onlineshop.model.Session;
import ir.ac.aut.onlineshop.model.User;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.util.Base64;
import java.util.UUID;

/** Manages backup codes, recovery authorization and session invalidation. */
final class RecoveryService {
    private static final Duration RECOVERY_VALIDITY = Duration.ofMinutes(15);
    private final RecoveryData data;
    private final Clock clock;
    private final AccessControl access;
    private final PasswordHasher hasher;
    private final SecureRandom recoveryRandom = new SecureRandom();

    RecoveryService(RecoveryData data, Clock clock, AccessControl access, PasswordHasher hasher) {
        this.data = data;
        this.clock = clock;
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
        data.removeChallengesForUser(user.id());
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
        User user = data.listUsers().stream()
                .filter(candidate -> ContactDirectory.matches(candidate, registeredContact))
                .findFirst().orElse(null);
        if (user == null || !user.isActive()
                || !user.matchesRecoveryCode(recoveryCode, hasher::verify)) {
            throw new DomainException("Invalid recovery credentials");
        }
        String token = UUID.randomUUID().toString();
        data.saveChallenge(new RecoveryChallenge(token, user.id(),
                clock.instant().plus(RECOVERY_VALIDITY)));
        return token;
    }

    public void completeRecovery(String token, String newPassword) {
        RecoveryChallenge challenge = data.findChallenge(token);
        if (challenge == null || !clock.instant().isBefore(challenge.expiresAt())) {
            throw new DomainException("Recovery authorization is invalid or expired");
        }
        String digest = hasher.hash(newPassword);
        User user = data.findUser(challenge.userId());
        user.setPasswordDigest(digest);
        user.clearRecoveryCodeDigest();
        data.removeChallengesForUser(challenge.userId());
        // Invalidate all active sessions after a password reset.
        for (Session session : data.listSessions()) {
            if (session.userId().equals(challenge.userId())) {
                session.invalidate();
            }
        }
    }

}
