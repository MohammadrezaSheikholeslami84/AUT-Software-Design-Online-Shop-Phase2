package ir.ac.aut.onlineshop.model;

import java.time.Instant;
import java.util.List;
import java.util.Objects;

/** Mutable order lifecycle; its purchased lines and total are immutable snapshots. */
public final class Order {
    private final String id;
    private final String customerId;
    private final List<OrderLine> lines;
    private final Money amount;
    private final Instant createdAt;
    private AddressDetails shippingAddress;
    private OrderStatus status = OrderStatus.DRAFT;
    private boolean stockReserved;

    public Order(String id, String customerId, List<OrderLine> lines, Instant createdAt) {
        if (id == null || id.isBlank() || customerId == null || customerId.isBlank()) {
            throw new IllegalArgumentException("Order ID and customer ID are required");
        }
        this.id = id;
        this.customerId = customerId;
        this.lines = List.copyOf(Objects.requireNonNull(lines));
        this.createdAt = Objects.requireNonNull(createdAt);
        if (this.lines.isEmpty()) {
            throw new IllegalArgumentException("An order needs at least one item");
        }
        if (this.lines.stream().map(OrderLine::productId).distinct().count() != this.lines.size()) {
            throw new IllegalArgumentException("Duplicate order product IDs are not allowed");
        }
        Money result = Money.ZERO;
        for (OrderLine line : this.lines) {
            result = result.plus(line.total());
        }
        amount = result;
    }

    public String id() {
        return id;
    }

    public String customerId() {
        return customerId;
    }

    public List<OrderLine> lines() {
        return lines;
    }

    public Money amount() {
        return amount;
    }

    public Instant createdAt() {
        return createdAt;
    }

    public AddressDetails shippingAddress() {
        return shippingAddress;
    }

    public OrderStatus status() {
        return status;
    }

    public boolean isStockReserved() {
        return stockReserved;
    }

    public void chooseAddress(AddressDetails address) {
        if (status != OrderStatus.DRAFT) {
            throw new DomainException(
                    "Shipping address cannot be changed after checkout confirmation");
        }
        shippingAddress = Objects.requireNonNull(address);
    }

    public void markAwaitingPayment() {
        if (status != OrderStatus.DRAFT || shippingAddress == null || !stockReserved) {
            throw new DomainException("Order must have address and reserved items");
        }
        status = OrderStatus.PENDING_PAYMENT;
    }

    public void markStockReserved() {
        if (status == OrderStatus.PAID || status == OrderStatus.CANCELLED || stockReserved) {
            throw new DomainException("Order items are already reserved, paid or cancelled");
        }
        stockReserved = true;
    }

    public void releaseReservation() {
        if (!stockReserved || status == OrderStatus.PAID) {
            throw new DomainException("No releasable reservation exists");
        }
        stockReserved = false;
    }

    public void markPaid() {
        if (status != OrderStatus.PENDING_PAYMENT || !stockReserved) {
            throw new DomainException("Order is not ready for successful payment");
        }
        status = OrderStatus.PAID;
        // Payment consumes the reserved stock; it is no longer releasable.
        stockReserved = false;
    }

    /**
     * REQUIRES: order is DRAFT or PENDING_PAYMENT and its reservation was already released.
     * MODIFIES: this order.
     * EFFECTS: moves the order to the terminal CANCELLED state.
     */
    public void cancel() {
        if (status != OrderStatus.DRAFT && status != OrderStatus.PENDING_PAYMENT) {
            throw new DomainException("Only an unpaid, active order can be cancelled");
        }
        if (stockReserved) {
            throw new DomainException("Release reserved stock before cancelling the order");
        }
        status = OrderStatus.CANCELLED;
    }
}
