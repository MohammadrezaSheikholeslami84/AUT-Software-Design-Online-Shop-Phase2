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
import ir.ac.aut.onlineshop.repository.OrderRepository;
import ir.ac.aut.onlineshop.repository.PaymentRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Checkout is three operations: start draft, choose address, confirm and reserve.
 * An unpaid order can be cancelled, which returns its reserved stock.
 */
public final class OrderService {
    private final OrderRepository orders;
    private final PaymentRepository payments;
    private final Clock clock;
    private final AccessControl access;
    private final CartService carts;
    private final InventoryService inventory;
    private final CatalogService catalog;

    public OrderService(OrderRepository orders, PaymentRepository payments, Clock clock,
                        AccessControl access, CartService carts, InventoryService inventory,
                        CatalogService catalog) {
        this.orders = Objects.requireNonNull(orders, "orders");
        this.payments = Objects.requireNonNull(payments, "payments");
        this.clock = Objects.requireNonNull(clock, "clock");
        this.access = Objects.requireNonNull(access, "access");
        this.carts = Objects.requireNonNull(carts, "carts");
        this.inventory = Objects.requireNonNull(inventory, "inventory");
        this.catalog = Objects.requireNonNull(catalog, "catalog");
    }

    /**
     * REQUIRES: a customer with at least one delivery address and a nonempty cart whose
     *           products are available in the requested quantities.
     * MODIFIES: order store; cart price snapshots.
     * EFFECTS: refreshes every cart line to the product's current price, then creates a
     *          DRAFT order whose amount is calculated from those current prices.
     */
    public String beginCheckout(String sessionToken) {
        User customer = access.requireCustomer(sessionToken);
        if (customer.addresses().isEmpty()) {
            throw new DomainException("Add a delivery address before checkout");
        }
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
        carts.save(cart);
        List<OrderLine> items = cart.lines().stream().map(OrderLine::fromCartLine).toList();
        Order order = new Order(UUID.randomUUID().toString(), cart.ownerId(), items, clock.instant());
        orders.save(order);
        return order.id();
    }

    public void selectShippingAddress(String sessionToken, String orderId, String addressId) {
        Order order = ownOrder(sessionToken, orderId);
        User owner = access.requireCustomer(sessionToken);
        AddressDetails address = owner.requireAddress(addressId).details();
        order.chooseAddress(address);
        orders.save(order);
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
        orders.save(order);
        cart.clear();
        carts.save(cart);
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
        if (!payments.findByOrderIdAndStatus(order.id(), PaymentStatus.PENDING).isEmpty()) {
            throw new DomainException(
                    "A payment is still being processed; refresh its result before cancelling");
        }
        inventory.release(order, InventoryChangeReason.ORDER_CANCELLATION_RELEASE);
        order.cancel();
        orders.save(order);
    }

    public OrderView myOrder(String sessionToken, String orderId) {
        return project(ownOrder(sessionToken, orderId));
    }

    public List<OrderView> myOrders(String sessionToken) {
        String userId = access.requireCustomer(sessionToken).id();
        return orders.findByCustomerId(userId).stream().map(this::project).toList();
    }

    public List<OrderView> allOrders(String administratorToken, OrderStatus filter) {
        access.requireAdministrator(administratorToken);
        List<Order> found = filter == null ? orders.findAll() : orders.findByStatus(filter);
        return found.stream().map(this::project).toList();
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
        return orders.findById(orderId)
                .orElseThrow(() -> new DomainException("Order not found"));
    }

    /** Saves an order whose state the payment use case changed. */
    void save(Order order) {
        orders.save(order);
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
