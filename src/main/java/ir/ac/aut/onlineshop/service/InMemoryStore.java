package ir.ac.aut.onlineshop.service;

import ir.ac.aut.onlineshop.model.Order;
import ir.ac.aut.onlineshop.model.PaymentAttempt;
import ir.ac.aut.onlineshop.repository.OrderRepository;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Package-private in-memory implementation detail, NOT an independent architectural layer. */
final class InMemoryStore implements OrderData, PaymentData {
    private final Map<String, PaymentAttempt> payments = new LinkedHashMap<>();
    private final OrderRepository orders;

    /** Orders are already kept by the shared repository the migrated services use. */
    InMemoryStore(OrderRepository orders) {
        this.orders = orders;
    }

    @Override
    public Order findOrder(String key) {
        return orders.findById(key).orElse(null);
    }

    @Override
    public void saveOrder(Order value) {
        orders.save(value);
    }

    @Override
    public List<Order> listOrders() {
        return orders.findAll();
    }

    @Override
    public PaymentAttempt findPayment(String key) {
        return payments.get(key);
    }

    @Override
    public void savePayment(PaymentAttempt value) {
        payments.put(value.gatewayReference(), value);
    }

    @Override
    public List<PaymentAttempt> listPayments() {
        return List.copyOf(payments.values());
    }
}
