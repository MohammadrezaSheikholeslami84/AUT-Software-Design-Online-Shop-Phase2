package ir.ac.aut.onlineshop.model;

import java.util.Objects;

/**
 * A saved address-book entry has identity across edits and default-selection changes.
 * Its immutable AddressDetails is a value object. The ID alone is not the reason
 * for the entity classification; the entry has its own domain lifecycle.
 */
public final class Address {
    private final String id;
    private AddressDetails details;
    private boolean defaultAddress;

    public Address(String id, AddressDetails details, boolean defaultAddress) {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("Address ID is required");
        }
        this.id = id;
        this.details = Objects.requireNonNull(details);
        this.defaultAddress = defaultAddress;
    }

    public String id() {
        return id;
    }

    public AddressDetails details() {
        return details;
    }

    public boolean isDefaultAddress() {
        return defaultAddress;
    }

    public void update(AddressDetails newDetails) {
        details = Objects.requireNonNull(newDetails);
    }

    public void setDefaultAddress(boolean isDefault) {
        defaultAddress = isDefault;
    }
}
