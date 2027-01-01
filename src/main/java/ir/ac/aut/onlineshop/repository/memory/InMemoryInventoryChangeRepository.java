package ir.ac.aut.onlineshop.repository.memory;

import ir.ac.aut.onlineshop.model.InventoryChange;
import ir.ac.aut.onlineshop.repository.InventoryChangeRepository;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** Inventory audit trail kept in recording order. */
public final class InMemoryInventoryChangeRepository implements InventoryChangeRepository {
    private final List<InventoryChange> changes = new ArrayList<>();

    @Override
    public List<InventoryChange> findByProductId(String productId) {
        return changes.stream().filter(change -> change.productId().equals(productId)).toList();
    }

    @Override
    public void append(InventoryChange change) {
        changes.add(Objects.requireNonNull(change, "change"));
    }
}
