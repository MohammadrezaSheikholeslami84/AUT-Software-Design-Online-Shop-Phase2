package ir.ac.aut.onlineshop.service;

import ir.ac.aut.onlineshop.model.InventoryChange;
import ir.ac.aut.onlineshop.model.Order;
import ir.ac.aut.onlineshop.model.Product;
import java.util.List;

/** Storage operations required by InventoryService.
 * Lookups return null if absent; lists are immutable snapshots of managed entities.
 * Managed domain entities retain identity and may be changed by their domain methods.
 */
interface InventoryData {
    List<Product> listProducts();
    List<Order> listOrders();
    void appendInventoryChange(InventoryChange change);
    List<InventoryChange> listInventoryChanges();
}
