package ir.ac.aut.onlineshop.service;

import ir.ac.aut.onlineshop.model.Order;
import ir.ac.aut.onlineshop.model.PaymentAttempt;
import java.util.List;

/** Storage operations required by OrderService.
 * Lookups return null if absent; lists are immutable snapshots of managed entities.
 * Managed domain entities retain identity and may be changed by their domain methods.
 */
interface OrderData {
    Order findOrder(String key);
    List<Order> listOrders();
    void saveOrder(Order value);
    List<PaymentAttempt> listPayments();
}
