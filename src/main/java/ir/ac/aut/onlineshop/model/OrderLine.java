package ir.ac.aut.onlineshop.model;

/** Snapshot cannot change even if a product is edited or deactivated. */
public record OrderLine(String productId, String productName, Money unitPrice, int quantity) {
    public OrderLine {
        if (productId == null || productId.isBlank() || productName == null
                || productName.isBlank() || unitPrice == null || quantity < 1) {
            throw new IllegalArgumentException("Invalid order line");
        }
    }

    public Money total() {
        return unitPrice.times(quantity);
    }

    public static OrderLine fromCartLine(CartLine line) {
        return new OrderLine(line.productId(), line.productName(),
                line.unitPrice(), line.quantity());
    }
}
