package ir.ac.aut.onlineshop.service;

import ir.ac.aut.onlineshop.model.Address;
import ir.ac.aut.onlineshop.model.AddressDetails;
import ir.ac.aut.onlineshop.model.DomainException;
import ir.ac.aut.onlineshop.model.Role;
import ir.ac.aut.onlineshop.model.Session;
import ir.ac.aut.onlineshop.model.ShoppingCart;
import ir.ac.aut.onlineshop.model.User;
import ir.ac.aut.onlineshop.repository.CartRepository;
import ir.ac.aut.onlineshop.repository.SessionRepository;
import ir.ac.aut.onlineshop.repository.UserRepository;
import java.time.Clock;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/** Registration, session management, profile, address ownership and demo password recovery. */
public final class AccountService {
    private final UserRepository users;
    private final SessionRepository sessions;
    private final CartRepository carts;
    private final Clock clock;
    private final AccessControl access;
    private final PasswordHasher hasher;
    private final RecoveryService recovery;

    public AccountService(UserRepository users, SessionRepository sessions, CartRepository carts,
                          Clock clock, AccessControl access, PasswordHasher hasher,
                          RecoveryService recovery) {
        this.users = Objects.requireNonNull(users, "users");
        this.sessions = Objects.requireNonNull(sessions, "sessions");
        this.carts = Objects.requireNonNull(carts, "carts");
        this.clock = Objects.requireNonNull(clock, "clock");
        this.access = Objects.requireNonNull(access, "access");
        this.hasher = Objects.requireNonNull(hasher, "hasher");
        this.recovery = Objects.requireNonNull(recovery, "recovery");
    }

    /** REQUIRES: valid unique email/phone and password. MODIFIES: users, carts. */
    public String register(String fullName, String email, String phone, String password) {
        validateContacts(email, phone, null);
        return createUser(fullName, email, phone, password, Role.CUSTOMER).id();
    }

    /**
     * Registration as offered to a new customer: creates the account and its first
     * single-use recovery code in one use case, without opening a login session.
     */
    public Registration registerWithRecoveryCode(
            String fullName, String email, String phone, String password) {
        validateContacts(email, phone, null);
        User user = createUser(fullName, email, phone, password, Role.CUSTOMER);
        return new Registration(user.id(), recovery.issueRecoveryCodeFor(user));
    }

    /** Startup-only seed called by the composition root; no controller exposes it. */
    public String bootstrapAdministrator(String fullName, String email, String password) {
        validateContacts(email, null, null);
        return createUser(fullName, email, null, password, Role.ADMINISTRATOR).id();
    }

    private User createUser(String name, String email, String phone, String password, Role role) {
        String digest = hasher.hash(password);
        User user = new User(
                UUID.randomUUID().toString(), name, email, phone, digest, role, clock.instant());
        users.save(user);
        carts.save(new ShoppingCart(user.id()));
        return user;
    }

    public String login(String emailOrPhone, String password) {
        if (emailOrPhone == null || emailOrPhone.isBlank()
                || password == null || password.isBlank()) {
            throw new IllegalArgumentException("Login credentials cannot be empty");
        }
        User user = users.findByContact(emailOrPhone).orElse(null);
        if (user == null || !user.isActive() || !user.matchesPassword(password, hasher::verify)) {
            throw new DomainException("Invalid login credentials");
        }
        String token = UUID.randomUUID().toString();
        sessions.save(new Session(token, user.id(), clock.instant()));
        return token;
    }

    public void logout(String sessionToken) {
        access.requireAuthenticated(sessionToken);
        Session session = sessions.findByToken(sessionToken)
                .orElseThrow(() -> new DomainException("Login required"));
        session.invalidate();
        sessions.save(session);
    }

    public Profile viewProfile(String sessionToken) {
        User user = access.requireAuthenticated(sessionToken);
        return new Profile(user.id(), user.fullName(), user.email(), user.phone(), user.role());
    }

    public void updateProfile(String sessionToken, String fullName, String email, String phone) {
        User user = access.requireCustomer(sessionToken);
        validateContacts(email, phone, user.id());
        user.updateProfile(fullName, email, phone);
        users.save(user);
    }

    public String addAddress(String sessionToken, AddressDetails details, boolean defaultAddress) {
        User user = access.requireCustomer(sessionToken);
        String id = UUID.randomUUID().toString();
        user.addAddress(id, details, defaultAddress);
        users.save(user);
        return id;
    }

    public List<Address> addresses(String sessionToken) {
        return access.requireCustomer(sessionToken).addresses();
    }

    public void updateAddress(String sessionToken, String addressId, AddressDetails details) {
        User user = access.requireCustomer(sessionToken);
        user.updateAddress(addressId, details);
        users.save(user);
    }

    public void setDefaultAddress(String sessionToken, String addressId) {
        User user = access.requireCustomer(sessionToken);
        user.makeDefaultAddress(addressId);
        users.save(user);
    }

    public void removeAddress(String sessionToken, String addressId) {
        User user = access.requireCustomer(sessionToken);
        user.removeAddress(addressId);
        users.save(user);
    }

    public String issueRecoveryCode(String sessionToken) {
        return recovery.issueRecoveryCode(sessionToken);
    }

    public String startRecovery(String registeredContact, String recoveryCode) {
        return recovery.startRecovery(registeredContact, recoveryCode);
    }

    public void completeRecovery(String token, String newPassword) {
        recovery.completeRecovery(token, newPassword);
    }

    /** The domain model validates contact syntax; this rule enforces global uniqueness. */
    private void validateContacts(String email, String phone, String ownId) {
        if (email != null && !email.isBlank() && users.findByEmail(email)
                .filter(other -> !other.id().equals(ownId)).isPresent()) {
            throw new DomainException("Email is already registered");
        }
        if (phone != null && !phone.isBlank() && users.findByPhone(phone)
                .filter(other -> !other.id().equals(ownId)).isPresent()) {
            throw new DomainException("Phone is already registered");
        }
    }

    /** Public profile projection deliberately excludes passwords and private addresses. */
    public record Profile(String id, String fullName, String email, String phone, Role role) {
    }

    /** Result of registration: the new account and its recovery code, shown once. */
    public record Registration(String userId, String recoveryCode) {
    }
}
