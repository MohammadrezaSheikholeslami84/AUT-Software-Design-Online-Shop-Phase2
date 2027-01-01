package ir.ac.aut.onlineshop.service;

import ir.ac.aut.onlineshop.model.DomainException;
import ir.ac.aut.onlineshop.model.RecoveryChallenge;
import ir.ac.aut.onlineshop.model.Session;
import ir.ac.aut.onlineshop.model.User;
import ir.ac.aut.onlineshop.repository.RecoveryChallengeRepository;
import ir.ac.aut.onlineshop.repository.SessionRepository;
import ir.ac.aut.onlineshop.repository.UserRepository;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.util.Base64;
import java.util.Objects;
import java.util.UUID;

/** Manages backup codes, recovery authorization and session invalidation. */
public final class RecoveryService {
    private static final Duration RECOVERY_VALIDITY = Duration.ofMinutes(15);
    private final UserRepository users;
    private final SessionRepository sessions;
    private final RecoveryChallengeRepository challenges;
    private final Clock clock;
    private final AccessControl access;
    private final PasswordHasher hasher;
    private final SecureRandom recoveryRandom = new SecureRandom();

    public RecoveryService(UserRepository users, SessionRepository sessions,
                           RecoveryChallengeRepository challenges, Clock clock,
                           AccessControl access, PasswordHasher hasher) {
        this.users = Objects.requireNonNull(users, "users");
        this.sessions = Objects.requireNonNull(sessions, "sessions");
        this.challenges = Objects.requireNonNull(challenges, "challenges");
        this.clock = Objects.requireNonNull(clock, "clock");
        this.access = Objects.requireNonNull(access, "access");
        this.hasher = Objects.requireNonNull(hasher, "hasher");
    }

    /**
     * REQUIRES: an authenticated account holder.
     * MODIFIES: the user's backup-code digest and pending recovery challenges.
     * EFFECTS: returns a new high-entropy backup code ONCE; only its digest is saved.
     */
    public String issueRecoveryCode(String sessionToken) {
        return issueRecoveryCodeFor(access.requireAuthenticated(sessionToken));
    }

    /** Same effects as issueRecoveryCode, for an account that was just created. */
    String issueRecoveryCodeFor(User user) {
        byte[] bytes = new byte[32];
        recoveryRandom.nextBytes(bytes);
        String code = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        user.setRecoveryCodeDigest(hasher.hash(code));
        users.save(user);
        challenges.deleteByUserId(user.id());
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
        User user = users.findByContact(registeredContact).orElse(null);
        if (user == null || !user.isActive()
                || !user.matchesRecoveryCode(recoveryCode, hasher::verify)) {
            throw new DomainException("Invalid recovery credentials");
        }
        String token = UUID.randomUUID().toString();
        challenges.save(new RecoveryChallenge(token, user.id(),
                clock.instant().plus(RECOVERY_VALIDITY)));
        return token;
    }

    public void completeRecovery(String token, String newPassword) {
        RecoveryChallenge challenge = challenges.findByToken(token)
                .filter(found -> clock.instant().isBefore(found.expiresAt()))
                .orElseThrow(() -> new DomainException(
                        "Recovery authorization is invalid or expired"));
        String digest = hasher.hash(newPassword);
        User user = users.findById(challenge.userId())
                .orElseThrow(() -> new DomainException(
                        "Recovery authorization is invalid or expired"));
        user.setPasswordDigest(digest);
        user.clearRecoveryCodeDigest();
        users.save(user);
        challenges.deleteByUserId(challenge.userId());
        // Invalidate all active sessions after a password reset.
        for (Session session : sessions.findByUserId(challenge.userId())) {
            session.invalidate();
            sessions.save(session);
        }
    }
}
