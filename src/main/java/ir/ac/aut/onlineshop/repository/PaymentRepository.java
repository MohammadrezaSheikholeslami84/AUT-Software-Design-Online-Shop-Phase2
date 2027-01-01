package ir.ac.aut.onlineshop.repository;

import ir.ac.aut.onlineshop.model.PaymentAttempt;
import ir.ac.aut.onlineshop.model.PaymentStatus;
import java.util.List;
import java.util.Optional;

/** Access to payment attempts. Shared rules: see {@code package-info}. */
public interface PaymentRepository {
    /**
     * Used by: US23 duplicate-reference check, US24-US25 verification and refresh.
     * Input: a gateway reference. Returns the attempt, or empty when no attempt has it.
     * Throws DataAccessException when the lookup cannot complete.
     */
    Optional<PaymentAttempt> findByGatewayReference(String gatewayReference);

    /**
     * Used by: payment history of an order.
     * Input: an order ID. Returns that order's attempts in creation order, or an empty list.
     * Throws DataAccessException when the lookup cannot complete.
     */
    List<PaymentAttempt> findByOrderId(String orderId);

    /**
     * Used by: US23 reusing a pending attempt, order cancellation while a payment is open.
     * Input: an order ID and a non-null status. Returns that order's attempts in that
     * status, in creation order, or an empty list. Throws DataAccessException on failure.
     */
    List<PaymentAttempt> findByOrderIdAndStatus(String orderId, PaymentStatus status);

    /**
     * Used by: US23 new attempt, US24-US25 recording the verified outcome.
     * Input: a non-null attempt. After it returns, lookups by its gateway reference and order
     * observe its state. Throws DataAccessException when the write fails.
     */
    void save(PaymentAttempt payment);
}
