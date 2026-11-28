package ir.ac.aut.onlineshop.service;

import ir.ac.aut.onlineshop.model.Address;
import ir.ac.aut.onlineshop.model.AddressDetails;
import ir.ac.aut.onlineshop.model.DomainException;
import ir.ac.aut.onlineshop.model.Role;
import ir.ac.aut.onlineshop.model.Session;
import ir.ac.aut.onlineshop.model.ShoppingCart;
import ir.ac.aut.onlineshop.model.User;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.Base64;
import java.util.List;
import java.util.Locale;

/** Registration, session management, profile, address ownership and demo password recovery. */
public final class AccountService {
    private static final Duration RECOVERY_VALIDITY = Duration.ofMinutes(15);
    private final InMemoryStore store;
    private final AccessControl access;
    private final PasswordHasher hasher;
    private final SecureRandom recoveryRandom = new SecureRandom();

    AccountService(InMemoryStore store, AccessControl access, PasswordHasher hasher) {
        this.store = store;
        this.access = access;
        this.hasher = hasher;
    }

    /** REQUIRES: valid unique email/phone and password. MODIFIES: users, carts. */
    public String register(String fullName, String email, String phone, String password) {
        validateContacts(email, phone, null);
        return createUser(fullName, email, phone, password, Role.CUSTOMER);
    }

    /** Package-private startup-only seed; not part of the public customer API. */
    String bootstrapAdministrator(String fullName, String email, String password) {
        validateContacts(email, null, null);
        return createUser(fullName, email, null, password, Role.ADMINISTRATOR);
    }

    private String createUser(String name, String email, String phone, String password, Role role) {
        String digest = hasher.hash(password);
        User user = new User(
                store.nextId(), name, email, phone, digest, role, store.clock.instant());
        store.users.put(user.id(), user);
        store.carts.put(user.id(), new ShoppingCart(user.id()));
        return user.id();
    }

    public String login(String emailOrPhone, String password) {
        if (emailOrPhone == null || emailOrPhone.isBlank()
                || password == null || password.isBlank()) {
            throw new IllegalArgumentException("Login credentials cannot be empty");
        }
        User user = store.users.values().stream()
                .filter(candidate -> matchesContact(candidate, emailOrPhone))
                .findFirst().orElse(null);
        if (user == null || !user.isActive() || !user.matchesPassword(password, hasher::verify)) {
            throw new DomainException("Invalid login credentials");
        }
        String token = store.nextId();
        store.sessions.put(token, new Session(token, user.id(), store.clock.instant()));
        return token;
    }

    public void logout(String sessionToken) {
        access.requireAuthenticated(sessionToken);
        store.sessions.get(sessionToken).invalidate();
    }

    public Profile viewProfile(String sessionToken) {
        User user = access.requireAuthenticated(sessionToken);
        return new Profile(user.id(), user.fullName(), user.email(), user.phone(), user.role());
    }

    public void updateProfile(String sessionToken, String fullName, String email, String phone) {
        User user = access.requireCustomer(sessionToken);
        validateContacts(email, phone, user.id());
        user.updateProfile(fullName, email, phone);
    }

    public String addAddress(String sessionToken, AddressDetails details, boolean defaultAddress) {
        User user = access.requireCustomer(sessionToken);
        String id = store.nextId();
        user.addAddress(id, details, defaultAddress);
        return id;
    }

    public List<Address> addresses(String sessionToken) {
        return access.requireCustomer(sessionToken).addresses();
    }

    public void updateAddress(String sessionToken, String addressId, AddressDetails details) {
        access.requireCustomer(sessionToken).updateAddress(addressId, details);
    }

    public void setDefaultAddress(String sessionToken, String addressId) {
        access.requireCustomer(sessionToken).makeDefaultAddress(addressId);
    }

    public void removeAddress(String sessionToken, String addressId) {
        access.requireCustomer(sessionToken).removeAddress(addressId);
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
                .filter(candidate -> matchesContact(candidate, registeredContact))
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

    private void validateContacts(String email, String phone, String ownId) {
        // Domain model validates contact syntax; service enforces global uniqueness.
        for (User candidate : store.users.values()) {
            if (candidate.id().equals(ownId)) {
                continue;
            }
            if (email != null && !email.isBlank() && candidate.email() != null
                    && candidate.email().equalsIgnoreCase(email.trim())) {
                throw new DomainException("Email is already registered");
            }
            if (phone != null && !phone.isBlank() && phone.trim().equals(candidate.phone())) {
                throw new DomainException("Phone is already registered");
            }
        }
    }

    private boolean matchesContact(User user, String contact) {
        String candidate = contact.trim().toLowerCase(Locale.ROOT);
        return (user.email() != null && user.email().toLowerCase(Locale.ROOT).equals(candidate))
                || (user.phone() != null && user.phone().equals(candidate));
    }

    /** Public profile projection deliberately excludes passwords and private addresses. */
    public record Profile(String id, String fullName, String email, String phone, Role role) {
    }
}
