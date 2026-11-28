package ir.ac.aut.onlineshop.service;

import ir.ac.aut.onlineshop.model.Address;
import ir.ac.aut.onlineshop.model.AddressDetails;
import ir.ac.aut.onlineshop.model.DomainException;
import ir.ac.aut.onlineshop.model.Role;
import ir.ac.aut.onlineshop.model.Session;
import ir.ac.aut.onlineshop.model.ShoppingCart;
import ir.ac.aut.onlineshop.model.User;
import java.time.Clock;
import java.util.List;
import java.util.UUID;

/** Registration, session management, profile, address ownership and demo password recovery. */
public final class AccountService {
    private final AccountData data;
    private final Clock clock;
    private final AccessControl access;
    private final PasswordHasher hasher;
    private final RecoveryService recovery;

    AccountService(AccountData data, Clock clock, AccessControl access, PasswordHasher hasher,
                   RecoveryService recovery) {
        this.data = data;
        this.clock = clock;
        this.access = access;
        this.hasher = hasher;
        this.recovery = recovery;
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
                UUID.randomUUID().toString(), name, email, phone, digest, role, clock.instant());
        data.saveUser(user);
        data.saveCart(new ShoppingCart(user.id()));
        return user.id();
    }

    public String login(String emailOrPhone, String password) {
        if (emailOrPhone == null || emailOrPhone.isBlank()
                || password == null || password.isBlank()) {
            throw new IllegalArgumentException("Login credentials cannot be empty");
        }
        User user = data.listUsers().stream()
                .filter(candidate -> ContactDirectory.matches(candidate, emailOrPhone))
                .findFirst().orElse(null);
        if (user == null || !user.isActive() || !user.matchesPassword(password, hasher::verify)) {
            throw new DomainException("Invalid login credentials");
        }
        String token = UUID.randomUUID().toString();
        data.saveSession(new Session(token, user.id(), clock.instant()));
        return token;
    }

    public void logout(String sessionToken) {
        access.requireAuthenticated(sessionToken);
        data.findSession(sessionToken).invalidate();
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
        String id = UUID.randomUUID().toString();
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

    public String issueRecoveryCode(String sessionToken) {
        return recovery.issueRecoveryCode(sessionToken);
    }

    public String startRecovery(String registeredContact, String recoveryCode) {
        return recovery.startRecovery(registeredContact, recoveryCode);
    }

    public void completeRecovery(String token, String newPassword) {
        recovery.completeRecovery(token, newPassword);
    }

    private void validateContacts(String email, String phone, String ownId) {
        // Domain model validates contact syntax; service enforces global uniqueness.
        for (User candidate : data.listUsers()) {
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

    /** Public profile projection deliberately excludes passwords and private addresses. */
    public record Profile(String id, String fullName, String email, String phone, Role role) {
    }
}
