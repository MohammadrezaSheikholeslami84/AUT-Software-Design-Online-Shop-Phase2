package ir.ac.aut.onlineshop.service;

import ir.ac.aut.onlineshop.model.CartLine;
import ir.ac.aut.onlineshop.model.DomainException;
import ir.ac.aut.onlineshop.model.Money;
import ir.ac.aut.onlineshop.model.Product;
import ir.ac.aut.onlineshop.model.ShoppingCart;
import ir.ac.aut.onlineshop.model.User;
import java.util.List;

/** Only the authenticated cart owner may issue cart commands. */
public final class CartService {
    private final InMemoryStore store;
    private final AccessControl access;
    private final CatalogService catalog;

    CartService(InMemoryStore store, AccessControl access, CatalogService catalog) {
        this.store = store;
        this.access = access;
        this.catalog = catalog;
    }

    public void addProduct(String sessionToken, String productId, int quantity) {
        ShoppingCart cart = ownCart(sessionToken);
        Product product = catalog.requireAvailableProduct(productId);
        if (quantity < 1 || (long) cart.quantityOf(productId) + quantity > product.stock()) {
            throw new DomainException("Requested cart quantity exceeds available stock");
        }
        cart.addProduct(product, quantity);
    }

    public CartView view(String sessionToken) {
        ShoppingCart cart = ownCart(sessionToken);
        return new CartView(cart.ownerId(), cart.lines(), cart.total());
    }

    public void changeQuantity(String sessionToken, String productId, int newQuantity) {
        ShoppingCart cart = ownCart(sessionToken);
        Product product = catalog.requireAvailableProduct(productId);
        if (newQuantity < 1 || newQuantity > product.stock()) {
            throw new DomainException("Quantity must be at least one and within stock");
        }
        cart.changeQuantity(productId, newQuantity);
    }

    public void removeProduct(String sessionToken, String productId) {
        ownCart(sessionToken).removeProduct(productId);
    }

    public void clear(String sessionToken) {
        ownCart(sessionToken).clear();
    }

    ShoppingCart ownCart(String sessionToken) {
        User user = access.requireCustomer(sessionToken);
        return store.carts.get(user.id());
    }

    /** Immutable, non-sensitive cart representation; no price may be supplied by CLI. */
    public record CartView(String ownerId, List<CartLine> items, Money total) {
        public CartView {
            items = List.copyOf(items);
        }
    }
}
