package ir.ac.aut.onlineshop.repository;

import ir.ac.aut.onlineshop.model.InventoryChange;
import java.util.List;

/** Append-only access to the inventory audit trail. Shared rules: see {@code package-info}. */
public interface InventoryChangeRepository {
    /**
     * Used by: US29 stock history.
     * Input: a product ID. Returns its changes in the order they were recorded, or an
     * empty list. Throws DataAccessException when the lookup cannot complete.
     */
    List<InventoryChange> findByProductId(String productId);

    /**
     * Used by: product creation, US29 adjustment, US20/US24 reservation and release.
     * Input: a non-null change. After it returns, findByProductId ends with it.
     * Throws DataAccessException when the write fails.
     */
    void append(InventoryChange change);
}
