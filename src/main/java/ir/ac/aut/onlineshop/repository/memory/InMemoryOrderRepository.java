package ir.ac.aut.onlineshop.repository.memory;

import ir.ac.aut.onlineshop.model.Order;
import ir.ac.aut.onlineshop.model.OrderStatus;
import ir.ac.aut.onlineshop.repository.OrderRepository;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/** Orders keyed by ID. */
public final class InMemoryOrderRepository implements OrderRepository {
    private final Map<String, Order> orders = new LinkedHashMap<>();

    @Override
    public Optional<Order> findById(String orderId) {
        return Optional.ofNullable(orderId == null ? null : orders.get(orderId));
    }

    @Override
    public List<Order> findByCustomerId(String customerId) {
        return orders.values().stream()
                .filter(order -> order.customerId().equals(customerId))
                .toList();
    }

    @Override
    public List<Order> findAll() {
        return List.copyOf(orders.values());
    }

    @Override
    public List<Order> findByStatus(OrderStatus status) {
        Objects.requireNonNull(status, "status");
        return orders.values().stream().filter(order -> order.status() == status).toList();
    }

    @Override
    public List<Order> findWithReservedStock() {
        return orders.values().stream().filter(Order::isStockReserved).toList();
    }

    @Override
    public void save(Order order) {
        Objects.requireNonNull(order, "order");
        orders.put(order.id(), order);
    }
}
