package ir.ac.aut.onlineshop.model;

import java.util.Objects;

/** Immutable value: item ID, unit-price snapshot, and strictly positive quantity. */
public record CartLine(String productId, String productName, Money unitPrice, int quantity) {
    public CartLine {
        if (productId == null || productId.isBlank()
                || productName == null || productName.isBlank()) {
            throw new IllegalArgumentException("Cart product ID and name are required");
        }
        Objects.requireNonNull(unitPrice);
        if (quantity < 1) {
            throw new IllegalArgumentException("Cart quantity must be positive");
        }
    }

    public Money lineTotal() {
        return unitPrice.times(quantity);
    }

    public CartLine withQuantity(int newQuantity) {
        return new CartLine(productId, productName, unitPrice, newQuantity);
    }
}
