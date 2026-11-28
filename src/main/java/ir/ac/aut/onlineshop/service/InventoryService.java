package ir.ac.aut.onlineshop.service;

import ir.ac.aut.onlineshop.model.DomainException;
import ir.ac.aut.onlineshop.model.InventoryChange;
import ir.ac.aut.onlineshop.model.InventoryChangeReason;
import ir.ac.aut.onlineshop.model.Order;
import ir.ac.aut.onlineshop.model.OrderLine;
import ir.ac.aut.onlineshop.model.Product;
import ir.ac.aut.onlineshop.model.User;
import java.time.Clock;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Inventory audit, administrator updates, and order reservation/release. */
public final class InventoryService {
    private final InventoryData data;
    private final Clock clock;
    private final AccessControl access;
    private final CatalogService catalog;

    InventoryService(InventoryData data, Clock clock, AccessControl access, CatalogService catalog) {
        this.data = data;
        this.clock = clock;
        this.access = access;
        this.catalog = catalog;
    }

    public Map<String, Integer> viewInventory(String administratorToken) {
        access.requireAdministrator(administratorToken);
        Map<String, Integer> snapshot = new LinkedHashMap<>();
        for (Product product : data.listProducts()) {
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
        return data.listInventoryChanges().stream()
                .filter(change -> change.productId().equals(productId)).toList();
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
    }

    private long reservedQuantity(String productId) {
        return data.listOrders().stream().filter(Order::isStockReserved)
                .flatMap(order -> order.lines().stream())
                .filter(line -> line.productId().equals(productId))
                .mapToLong(OrderLine::quantity).sum();
    }

    private void changeStock(
            Product product, int delta, InventoryChangeReason reason, String actor) {
        product.adjustStock(delta);
        data.appendInventoryChange(new InventoryChange(UUID.randomUUID().toString(),
                product.id(), delta, product.stock(), reason, actor, clock.instant()));
    }
}
