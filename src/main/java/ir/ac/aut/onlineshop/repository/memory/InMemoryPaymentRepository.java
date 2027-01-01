package ir.ac.aut.onlineshop.repository.memory;

import ir.ac.aut.onlineshop.model.PaymentAttempt;
import ir.ac.aut.onlineshop.model.PaymentStatus;
import ir.ac.aut.onlineshop.repository.PaymentRepository;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/** Payment attempts keyed by gateway reference. */
public final class InMemoryPaymentRepository implements PaymentRepository {
    private final Map<String, PaymentAttempt> payments = new LinkedHashMap<>();

    @Override
    public Optional<PaymentAttempt> findByGatewayReference(String gatewayReference) {
        return Optional.ofNullable(
                gatewayReference == null ? null : payments.get(gatewayReference));
    }

    @Override
    public List<PaymentAttempt> findByOrderId(String orderId) {
        return payments.values().stream()
                .filter(payment -> payment.orderId().equals(orderId))
                .toList();
    }

    @Override
    public List<PaymentAttempt> findByOrderIdAndStatus(String orderId, PaymentStatus status) {
        Objects.requireNonNull(status, "status");
        return payments.values().stream()
                .filter(payment -> payment.orderId().equals(orderId)
                        && payment.status() == status)
                .toList();
    }

    @Override
    public void save(PaymentAttempt payment) {
        Objects.requireNonNull(payment, "payment");
        payments.put(payment.gatewayReference(), payment);
    }
}
