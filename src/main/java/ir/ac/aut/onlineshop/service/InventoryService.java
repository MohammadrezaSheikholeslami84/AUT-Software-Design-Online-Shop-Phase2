package ir.ac.aut.onlineshop.service;

import ir.ac.aut.onlineshop.model.DomainException;
import ir.ac.aut.onlineshop.model.InventoryChange;
import ir.ac.aut.onlineshop.model.InventoryChangeReason;
import ir.ac.aut.onlineshop.model.Order;
import ir.ac.aut.onlineshop.model.OrderLine;
import ir.ac.aut.onlineshop.model.Product;
import ir.ac.aut.onlineshop.model.User;
import ir.ac.aut.onlineshop.repository.InventoryChangeRepository;
import ir.ac.aut.onlineshop.repository.OrderRepository;
import ir.ac.aut.onlineshop.repository.ProductRepository;
import java.time.Clock;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/** Inventory audit, administrator updates, and order reservation/release. */
public final class InventoryService {
    private final ProductRepository products;
    private final OrderRepository orders;
    private final InventoryChangeRepository changes;
    private final Clock clock;
    private final AccessControl access;
    private final CatalogService catalog;

    public InventoryService(ProductRepository products, OrderRepository orders,
                            InventoryChangeRepository changes, Clock clock,
                            AccessControl access, CatalogService catalog) {
        this.products = Objects.requireNonNull(products, "products");
        this.orders = Objects.requireNonNull(orders, "orders");
        this.changes = Objects.requireNonNull(changes, "changes");
        this.clock = Objects.requireNonNull(clock, "clock");
        this.access = Objects.requireNonNull(access, "access");
        this.catalog = Objects.requireNonNull(catalog, "catalog");
    }

    public Map<String, Integer> viewInventory(String administratorToken) {
        access.requireAdministrator(administratorToken);
        Map<String, Integer> snapshot = new LinkedHashMap<>();
        for (Product product : products.findAll()) {
            snapshot.put(product.id(), product.stock());
        }
        return Map.copyOf(snapshot);
    }

    public void adjustStock(String administratorToken, String productId, int signedDelta) {
        User admin = access.requireAdministrator(administratorToken);
        Product product = catalog.requireProduct(productId);
        // Preserve room to release every existing reservation if payment later fails.
        long availableAfter = (long) product.stock() + signedDelta;
        if (availableAfter + reservedQuantity(productId) > Integer.MAX_VALUE) {
            throw new DomainException("Stock would overflow if pending orders were released");
        }
        changeStock(product, signedDelta, InventoryChangeReason.ADMIN_ADJUSTMENT, admin.id());
    }

    public List<InventoryChange> stockHistory(String administratorToken, String productId) {
        access.requireAdministrator(administratorToken);
        catalog.requireProduct(productId);
        return changes.findByProductId(productId);
    }

    /** Prevalidates every line, then updates all stock quantities in a single-threaded store. */
    void reserve(Order order) {
        if (order.isStockReserved()) {
            throw new DomainException("This order is already reserved");
        }
        for (OrderLine line : order.lines()) {
            Product product = catalog.requireAvailableProduct(line.productId());
            if (product.stock() < line.quantity()) {
                throw new DomainException("Insufficient stock for: " + product.name());
            }
        }
        for (OrderLine line : order.lines()) {
            Product product = catalog.requireProduct(line.productId());
            changeStock(product, -line.quantity(),
                    InventoryChangeReason.ORDER_RESERVATION, order.id());
        }
        order.markStockReserved();
        orders.save(order);
    }

    /** EFFECTS: returns reserved stock to inventory, audited with the given reason. */
    void release(Order order, InventoryChangeReason reason) {
        if (reason != InventoryChangeReason.FAILED_PAYMENT_RELEASE
                && reason != InventoryChangeReason.ORDER_CANCELLATION_RELEASE) {
            throw new IllegalArgumentException("Not a reservation release reason");
        }
        if (!order.isStockReserved()) {
            return;
        }
        // Validate the entire release before changing any product or writing audit events.
        for (OrderLine line : order.lines()) {
            Product product = catalog.requireProduct(line.productId());
            if ((long) product.stock() + line.quantity() > Integer.MAX_VALUE) {
                throw new DomainException("Cannot safely release reserved stock");
            }
        }
        for (OrderLine line : order.lines()) {
            Product product = catalog.requireProduct(line.productId());
            changeStock(product, line.quantity(), reason, order.id());
        }
        order.releaseReservation();
        orders.save(order);
    }

    private long reservedQuantity(String productId) {
        return orders.findWithReservedStock().stream()
                .flatMap(order -> order.lines().stream())
                .filter(line -> line.productId().equals(productId))
                .mapToLong(OrderLine::quantity).sum();
    }

    private void changeStock(
            Product product, int delta, InventoryChangeReason reason, String actor) {
        product.adjustStock(delta);
        products.save(product);
        changes.append(new InventoryChange(UUID.randomUUID().toString(),
                product.id(), delta, product.stock(), reason, actor, clock.instant()));
    }
}
