package ir.ac.aut.onlineshop.service;

import ir.ac.aut.onlineshop.model.AddressDetails;
import ir.ac.aut.onlineshop.model.CartLine;
import ir.ac.aut.onlineshop.model.DomainException;
import ir.ac.aut.onlineshop.model.InventoryChangeReason;
import ir.ac.aut.onlineshop.model.Money;
import ir.ac.aut.onlineshop.model.Order;
import ir.ac.aut.onlineshop.model.OrderLine;
import ir.ac.aut.onlineshop.model.OrderStatus;
import ir.ac.aut.onlineshop.model.PaymentStatus;
import ir.ac.aut.onlineshop.model.Product;
import ir.ac.aut.onlineshop.model.ShoppingCart;
import ir.ac.aut.onlineshop.model.User;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.time.Clock;
import java.util.UUID;

/**
 * Checkout is three operations: start draft, choose address, confirm and reserve.
 * An unpaid order can be cancelled, which returns its reserved stock.
 */
public final class OrderService {
    private final OrderData data;
    private final Clock clock;
    private final AccessControl access;
    private final CartService carts;
    private final InventoryService inventory;
    private final CatalogService catalog;

    OrderService(OrderData data, Clock clock, AccessControl access, CartService carts,
                 InventoryService inventory, CatalogService catalog) {
        this.data = data;
        this.clock = clock;
        this.access = access;
        this.carts = carts;
        this.inventory = inventory;
        this.catalog = catalog;
    }

    /**
     * REQUIRES: nonempty cart whose products are available in the requested quantities.
     * MODIFIES: order store; cart price snapshots.
     * EFFECTS: refreshes every cart line to the product's current price, then creates a
     *          DRAFT order whose amount is calculated from those current prices.
     */
    public String beginCheckout(String sessionToken) {
        ShoppingCart cart = carts.ownCart(sessionToken);
        if (cart.isEmpty()) {
            throw new DomainException("Cannot check out with an empty cart");
        }
        List<Product> products = new ArrayList<>();
        for (CartLine line : cart.lines()) {
            Product product = catalog.requireAvailableProduct(line.productId());
            if (product.stock() < line.quantity()) {
                throw new DomainException("Product stock changed; update cart before checkout");
            }
            products.add(product);
        }
        // Validate everything first, then refresh, so a failed checkout leaves the cart as-is.
        products.forEach(cart::refreshProduct);
        List<OrderLine> items = cart.lines().stream().map(OrderLine::fromCartLine).toList();
        Order order = new Order(UUID.randomUUID().toString(), cart.ownerId(), items, clock.instant());
        data.saveOrder(order);
        return order.id();
    }

    public void selectShippingAddress(String sessionToken, String orderId, String addressId) {
        Order order = ownOrder(sessionToken, orderId);
        User owner = access.requireCustomer(sessionToken);
        AddressDetails address = owner.requireAddress(addressId).details();
        order.chooseAddress(address);
    }

    /** REQUIRES: same cart and sufficient current stock. MODIFIES: stock, cart, order. */
    public OrderView confirmCheckout(String sessionToken, String orderId) {
        Order order = ownOrder(sessionToken, orderId);
        if (order.status() != OrderStatus.DRAFT || order.shippingAddress() == null) {
            throw new DomainException("Choose shipping address before confirming checkout");
        }
        ShoppingCart cart = carts.ownCart(sessionToken);
        if (!order.lines().equals(cart.lines().stream().map(OrderLine::fromCartLine).toList())) {
            throw new DomainException("Cart changed after checkout started; start checkout again");
        }
        for (OrderLine line : order.lines()) {
            Product product = catalog.requireAvailableProduct(line.productId());
            if (!product.price().equals(line.unitPrice())) {
                throw new DomainException(
                        "Product price changed after checkout started; start checkout again");
            }
        }
        inventory.reserve(order);
        order.markAwaitingPayment();
        cart.clear();
        return project(order);
    }

    /**
     * REQUIRES: the caller owns an unpaid DRAFT or PENDING_PAYMENT order with no
     *           payment attempt still awaiting the gateway.
     * MODIFIES: order, product stock, inventory audit.
     * EFFECTS: releases any reserved stock and marks the order CANCELLED.
     */
    public OrderView cancelMyOrder(String sessionToken, String orderId) {
        Order order = ownOrder(sessionToken, orderId);
        cancel(order);
        return project(order);
    }

    /** Same effects as cancelMyOrder, for any customer's unpaid order (administrator only). */
    public OrderView cancelOrderAsAdministrator(String administratorToken, String orderId) {
        access.requireAdministrator(administratorToken);
        Order order = requireOrder(orderId);
        cancel(order);
        return project(order);
    }

    private void cancel(Order order) {
        if (order.status() != OrderStatus.DRAFT
                && order.status() != OrderStatus.PENDING_PAYMENT) {
            throw new DomainException("Only an unpaid, active order can be cancelled");
        }
        boolean paymentInProgress = data.listPayments().stream()
                .anyMatch(payment -> payment.orderId().equals(order.id())
                        && payment.status() == PaymentStatus.PENDING);
        if (paymentInProgress) {
            throw new DomainException(
                    "A payment is still being processed; refresh its result before cancelling");
        }
        inventory.release(order, InventoryChangeReason.ORDER_CANCELLATION_RELEASE);
        order.cancel();
    }

    public OrderView myOrder(String sessionToken, String orderId) {
        return project(ownOrder(sessionToken, orderId));
    }

    public List<OrderView> myOrders(String sessionToken) {
        String userId = access.requireCustomer(sessionToken).id();
        return data.listOrders().stream().filter(order -> order.customerId().equals(userId))
                .map(this::project).toList();
    }

    public List<OrderView> allOrders(String administratorToken, OrderStatus filter) {
        access.requireAdministrator(administratorToken);
        return data.listOrders().stream()
                .filter(order -> filter == null || order.status() == filter)
                .map(this::project).toList();
    }

    public OrderView administrativeOrder(String administratorToken, String orderId) {
        access.requireAdministrator(administratorToken);
        return project(requireOrder(orderId));
    }

    Order ownOrder(String sessionToken, String orderId) {
        Order order = requireOrder(orderId);
        access.requireOwner(sessionToken, order.customerId());
        return order;
    }

    Order requireOrder(String orderId) {
        Order order = data.findOrder(orderId);
        if (order == null) {
            throw new DomainException("Order not found");
        }
        return order;
    }

    OrderView project(Order order) {
        return new OrderView(order.id(), order.customerId(), order.lines(), order.amount(),
                order.shippingAddress(), order.status(), order.createdAt());
    }

    public record OrderView(String id, String customerId, List<OrderLine> items, Money amount,
                            AddressDetails address, OrderStatus status, Instant createdAt) {
        public OrderView {
            items = List.copyOf(items);
        }
    }
}
