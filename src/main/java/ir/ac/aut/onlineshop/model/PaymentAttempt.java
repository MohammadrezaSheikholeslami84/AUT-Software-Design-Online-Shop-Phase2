package ir.ac.aut.onlineshop.model;

import java.time.Instant;
import java.util.Objects;

/** Gateway reference is unique and the result may be recorded only once. */
public final class PaymentAttempt {
    private final String id;
    private final String orderId;
    private final String gatewayReference;
    private final Money requestedAmount;
    private final Instant createdAt;
    private PaymentStatus status = PaymentStatus.PENDING;

    public PaymentAttempt(String id, String orderId, String gatewayReference,
                          Money requestedAmount, Instant createdAt) {
        if (id == null || id.isBlank() || orderId == null || orderId.isBlank()
                || gatewayReference == null || gatewayReference.isBlank()) {
            throw new IllegalArgumentException("Payment and order references are required");
        }
        this.id = id;
        this.orderId = orderId;
        this.gatewayReference = gatewayReference;
        this.requestedAmount = Objects.requireNonNull(requestedAmount);
        this.createdAt = Objects.requireNonNull(createdAt);
    }

    public String id() {
        return id;
    }

    public String orderId() {
        return orderId;
    }

    public String gatewayReference() {
        return gatewayReference;
    }

    public Money requestedAmount() {
        return requestedAmount;
    }

    public PaymentStatus status() {
        return status;
    }

    public Instant createdAt() {
        return createdAt;
    }

    public void finish(PaymentStatus next) {
        Objects.requireNonNull(next, "Payment status cannot be null");
        if (status != PaymentStatus.PENDING || next == PaymentStatus.PENDING) {
            throw new DomainException("Completed payment cannot be recorded twice");
        }
        status = next;
    }
}
