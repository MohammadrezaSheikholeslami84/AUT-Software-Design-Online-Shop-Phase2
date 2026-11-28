package ir.ac.aut.onlineshop.model;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * A user owns addresses and protects the address/default-address invariant.
 * RI: addresses have unique IDs; exactly one default exists if nonempty.
 * Password digests are never returned by profile methods.
 */
public final class User {
    private final String id;
    private final Role role;
    private final Instant createdAt;
    private final Map<String, Address> addresses = new LinkedHashMap<>();
    private String fullName;
    private String email;
    private String phone;
    private String passwordDigest;
    private String recoveryCodeDigest;
    private boolean active = true;

    public User(String id, String fullName, String email, String phone,
                String passwordDigest, Role role, Instant createdAt) {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("User ID is required");
        }
        this.id = id;
        this.role = Objects.requireNonNull(role);
        this.createdAt = Objects.requireNonNull(createdAt);
        updateProfile(fullName, email, phone);
        setPasswordDigest(passwordDigest);
    }

    public String id() {
        return id;
    }

    public Role role() {
        return role;
    }

    public Instant createdAt() {
        return createdAt;
    }

    public String fullName() {
        return fullName;
    }

    public String email() {
        return email;
    }

    public String phone() {
        return phone;
    }

    public boolean isActive() {
        return active;
    }

    public void deactivate() {
        active = false;
    }

    public void updateProfile(String name, String newEmail, String newPhone) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Full name is required");
        }
        if ((newEmail == null || newEmail.isBlank())
                && (newPhone == null || newPhone.isBlank())) {
            throw new IllegalArgumentException("Email or phone is required");
        }
        String normalizedEmail = newEmail == null || newEmail.isBlank()
                ? null : newEmail.trim();
        String normalizedPhone = newPhone == null || newPhone.isBlank()
                ? null : newPhone.trim();
        if (normalizedEmail != null
                && !normalizedEmail.matches("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")) {
            throw new IllegalArgumentException("Invalid email format");
        }
        if (normalizedPhone != null && !normalizedPhone.matches("^\\+?[0-9]{7,15}$")) {
            throw new IllegalArgumentException("Phone must contain 7 to 15 digits");
        }
        fullName = name.trim();
        email = normalizedEmail;
        phone = normalizedPhone;
    }

    public boolean matchesPassword(
            String plainText, java.util.function.BiPredicate<String, String> verifier) {
        return verifier.test(plainText, passwordDigest);
    }

    public void setPasswordDigest(String newDigest) {
        if (newDigest == null || newDigest.isBlank()) {
            throw new IllegalArgumentException("Password digest is required");
        }
        passwordDigest = newDigest;
    }

    /** The backup code is never exposed by profile methods or stored in plain text. */
    public void setRecoveryCodeDigest(String newDigest) {
        if (newDigest == null || newDigest.isBlank()) {
            throw new IllegalArgumentException("Recovery digest is required");
        }
        recoveryCodeDigest = newDigest;
    }

    public boolean matchesRecoveryCode(
            String code, java.util.function.BiPredicate<String, String> verifier) {
        return recoveryCodeDigest != null && code != null
                && verifier.test(code, recoveryCodeDigest);
    }

    public void clearRecoveryCodeDigest() {
        recoveryCodeDigest = null;
    }

    /** REQUIRES: details is valid. MODIFIES: addresses. EFFECTS: adds one address. */
    public Address addAddress(String addressId, AddressDetails details, boolean asDefault) {
        if (addresses.containsKey(addressId)) {
            throw new DomainException("Address ID already belongs to this account");
        }
        Address address = new Address(addressId, details, asDefault || addresses.isEmpty());
        if (address.isDefaultAddress()) {
            addresses.values().forEach(existing -> existing.setDefaultAddress(false));
        }
        addresses.put(addressId, address);
        checkRep();
        return new Address(address.id(), address.details(), address.isDefaultAddress());
    }

    public void updateAddress(String addressId, AddressDetails details) {
        storedAddress(addressId).update(details);
        checkRep();
    }

    public void makeDefaultAddress(String addressId) {
        storedAddress(addressId);
        addresses.values().forEach(address ->
                address.setDefaultAddress(address.id().equals(addressId)));
        checkRep();
    }

    public void removeAddress(String addressId) {
        Address removed = addresses.remove(addressId);
        if (removed == null) {
            throw new DomainException("Address not found in this account");
        }
        if (removed.isDefaultAddress() && !addresses.isEmpty()) {
            addresses.values().iterator().next().setDefaultAddress(true);
        }
        checkRep();
    }

    public Address requireAddress(String addressId) {
        Address address = storedAddress(addressId);
        return new Address(address.id(), address.details(), address.isDefaultAddress());
    }

    private Address storedAddress(String addressId) {
        Address address = addresses.get(addressId);
        if (address == null) {
            throw new DomainException("Address does not belong to this account");
        }
        return address;
    }

    public List<Address> addresses() {
        // Copy elements: callers cannot mutate internal address objects through this list.
        List<Address> copies = new ArrayList<>();
        for (Address address : addresses.values()) {
            copies.add(new Address(address.id(), address.details(), address.isDefaultAddress()));
        }
        return List.copyOf(copies);
    }

    private void checkRep() {
        long defaults = addresses.values().stream().filter(Address::isDefaultAddress).count();
        assert defaults == (addresses.isEmpty() ? 0 : 1)
                : "Exactly one default address is required";
    }
}
