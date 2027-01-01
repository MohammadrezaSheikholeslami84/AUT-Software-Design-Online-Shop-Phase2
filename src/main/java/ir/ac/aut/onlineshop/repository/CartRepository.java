package ir.ac.aut.onlineshop.repository;

import ir.ac.aut.onlineshop.model.ShoppingCart;
import java.util.Optional;

/** Access to shopping carts, one per customer. Shared rules: see {@code package-info}. */
public interface CartRepository {
    /**
     * Used by: US15-US19 cart operations, US20 checkout.
     * Input: the owner's user ID. Returns that customer's cart, or empty when the customer
     * has none. Throws DataAccessException when the lookup cannot complete.
     */
    Optional<ShoppingCart> findByOwnerId(String ownerId);

    /**
     * Used by: US01 registration (empty cart), US15-US19, US20 (refresh and clear).
     * Input: a non-null cart. After it returns, findByOwnerId observes its state.
     * Throws DataAccessException when the write fails.
     */
    void save(ShoppingCart cart);
}
