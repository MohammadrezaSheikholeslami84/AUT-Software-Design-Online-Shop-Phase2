package ir.ac.aut.onlineshop.repository.memory;

import ir.ac.aut.onlineshop.model.ShoppingCart;
import ir.ac.aut.onlineshop.repository.CartRepository;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/** Carts keyed by owner ID. */
public final class InMemoryCartRepository implements CartRepository {
    private final Map<String, ShoppingCart> carts = new LinkedHashMap<>();

    @Override
    public Optional<ShoppingCart> findByOwnerId(String ownerId) {
        return Optional.ofNullable(ownerId == null ? null : carts.get(ownerId));
    }

    @Override
    public void save(ShoppingCart cart) {
        Objects.requireNonNull(cart, "cart");
        carts.put(cart.ownerId(), cart);
    }
}
