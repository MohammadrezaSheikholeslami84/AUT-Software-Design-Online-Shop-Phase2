package ir.ac.aut.onlineshop.model;

import java.time.Instant;

/** Immutable audit record: quantity is the signed delta, never a client price. */
public record InventoryChange(String id, String productId, int delta, int stockAfter,
                              InventoryChangeReason reason, String actorId, Instant happenedAt) {
    public InventoryChange {
        if (id == null || id.isBlank() || productId == null || productId.isBlank()
                || actorId == null || actorId.isBlank() || reason == null || happenedAt == null
                || stockAfter < 0) {
            throw new IllegalArgumentException("Inventory change must have valid audit data");
        }
    }
}
