package ir.ac.aut.onlineshop.model;

/** Value object; a delivery address is copied into an order before payment. */
public record AddressDetails(String recipientName, String phone, String country,
                             String city, String street, String postalCode, String label) {
    public AddressDetails {
        recipientName = required(recipientName, "Recipient");
        phone = required(phone, "Phone");
        if (!phone.matches("^\\+?[0-9]{7,15}$")) {
            throw new IllegalArgumentException("Phone must contain 7 to 15 digits");
        }
        country = required(country, "Country");
        city = required(city, "City");
        street = required(street, "Street");
        postalCode = required(postalCode, "Postal code");
        label = required(label, "Address label");
    }

    private static String required(String value, String name) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(name + " cannot be empty");
        }
        return value.trim();
    }
}
