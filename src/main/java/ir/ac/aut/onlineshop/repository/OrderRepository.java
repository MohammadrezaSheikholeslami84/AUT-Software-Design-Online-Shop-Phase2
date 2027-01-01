package ir.ac.aut.onlineshop.repository;

import ir.ac.aut.onlineshop.model.Order;
import ir.ac.aut.onlineshop.model.OrderStatus;
import java.util.List;
import java.util.Optional;

/** Access to orders. Shared rules: see {@code package-info}. */
public interface OrderRepository {
    /**
     * Used by: US20-US27 checkout, payment and order details, US36 administration.
     * Input: an order ID. Returns the order, or empty. Throws DataAccessException on failure.
     */
    Optional<Order> findById(String orderId);

    /**
     * Used by: US26 order history, US30-US31 purchase check for reviews and ratings.
     * Input: a customer ID. Returns that customer's orders in creation order, or an empty
     * list. Throws DataAccessException when the lookup cannot complete.
     */
    List<Order> findByCustomerId(String customerId);

    /**
     * Used by: US36 listing all orders without a status filter.
     * Returns every order in creation order. Throws DataAccessException on failure.
     */
    List<Order> findAll();

    /**
     * Used by: US36 status filter, US12 units sold (PAID orders).
     * Input: a non-null status. Returns orders in that status in creation order, or an
     * empty list. Throws DataAccessException when the lookup cannot complete.
     */
    List<Order> findByStatus(OrderStatus status);

    /**
     * Used by: US29 stock adjustment (capacity needed to release reservations).
     * Returns orders that currently hold reserved stock, in creation order.
     * Throws DataAccessException when the lookup cannot complete.
     */
    List<Order> findWithReservedStock();

    /**
     * Used by: US20-US25 checkout, payment and cancellation.
     * Input: a non-null order. After it returns, every lookup observes its state.
     * Throws DataAccessException when the write fails.
     */
    void save(Order order);
}
