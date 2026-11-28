package ir.ac.aut.onlineshop.model;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * ADT: product ID -> one positive quantity plus captured unit price.
 * AF(c) is the set of tuples (productId, quantity, recorded unitPrice) in lines.
 * RI: map key equals non-null line.productId; quantities positive; IDs unique.
 */
public final class ShoppingCart {
    private final String ownerId;
    private final Map<String, CartLine> lines = new LinkedHashMap<>();

    public ShoppingCart(String ownerId) {
        if (ownerId == null || ownerId.isBlank()) {
            throw new IllegalArgumentException("Shopping cart owner is required");
        }
        this.ownerId = ownerId;
    }

    public String ownerId() {
        return ownerId;
    }

    /**
     * REQUIRES: product exists, quantity > 0, stock supports total quantity.
     * MODIFIES: this cart.
     * EFFECTS: creates a new line with the current name/price, or increases an existing
     *          line's quantity without changing its captured name and unit price.
     */
    public void addProduct(Product product, int quantity) {
        Objects.requireNonNull(product);
        if (quantity < 1) {
            throw new IllegalArgumentException("Quantity must be positive");
        }
        CartLine previous = lines.get(product.id());
        long newQuantity = (long) quantity + (previous == null ? 0 : previous.quantity());
        if (newQuantity > Integer.MAX_VALUE) {
            throw new IllegalArgumentException("Quantity exceeds supported range");
        }
        CartLine next = previous == null
                ? new CartLine(product.id(), product.name(), product.price(), (int) newQuantity)
                : previous.withQuantity((int) newQuantity);
        lines.put(product.id(), next);
        checkRep();
    }

    /**
     * REQUIRES: product is already in this cart.
     * MODIFIES: this cart.
     * EFFECTS: replaces the line's name and unit-price snapshot with the product's
     *          current values, keeping the quantity; returns true if anything changed.
     */
    public boolean refreshProduct(Product product) {
        Objects.requireNonNull(product);
        CartLine previous = requireLine(product.id());
        CartLine current = new CartLine(
                product.id(), product.name(), product.price(), previous.quantity());
        lines.put(product.id(), current);
        checkRep();
        return !current.equals(previous);
    }

    public void changeQuantity(String productId, int newQuantity) {
        CartLine previous = requireLine(productId);
        lines.put(productId, previous.withQuantity(newQuantity));
        checkRep();
    }

    public void removeProduct(String productId) {
        requireLine(productId);
        lines.remove(productId);
        checkRep();
    }

    public int quantityOf(String productId) {
        CartLine line = lines.get(productId);
        return line == null ? 0 : line.quantity();
    }

    public void clear() {
        lines.clear();
        checkRep();
    }

    public boolean isEmpty() {
        return lines.isEmpty();
    }

    public List<CartLine> lines() {
        return List.copyOf(lines.values());
    }

    public Money total() {
        Money total = Money.ZERO;
        for (CartLine line : lines.values()) {
            total = total.plus(line.lineTotal());
        }
        return total;
    }

    private CartLine requireLine(String productId) {
        CartLine line = lines.get(productId);
        if (line == null) {
            throw new DomainException("Product is not in the shopping cart");
        }
        return line;
    }

    private void checkRep() {
        assert lines.entrySet().stream().allMatch(entry -> entry.getValue() != null
                && entry.getKey().equals(entry.getValue().productId())
                && entry.getValue().quantity() > 0) : "Invalid cart representation";
    }
}
