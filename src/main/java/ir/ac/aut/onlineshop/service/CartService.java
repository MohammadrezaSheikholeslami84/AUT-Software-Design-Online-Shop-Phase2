package ir.ac.aut.onlineshop.service;

import ir.ac.aut.onlineshop.model.CartLine;
import ir.ac.aut.onlineshop.model.DomainException;
import ir.ac.aut.onlineshop.model.Money;
import ir.ac.aut.onlineshop.model.Product;
import ir.ac.aut.onlineshop.model.ShoppingCart;
import ir.ac.aut.onlineshop.model.User;
import ir.ac.aut.onlineshop.repository.CartRepository;
import java.util.List;
import java.util.Objects;

/** Only the authenticated cart owner may issue cart commands. */
public final class CartService {
    private final CartRepository carts;
    private final AccessControl access;
    private final CatalogService catalog;

    public CartService(CartRepository carts, AccessControl access, CatalogService catalog) {
        this.carts = Objects.requireNonNull(carts, "carts");
        this.access = Objects.requireNonNull(access, "access");
        this.catalog = Objects.requireNonNull(catalog, "catalog");
    }

    public void addProduct(String sessionToken, String productId, int quantity) {
        ShoppingCart cart = ownCart(sessionToken);
        Product product = catalog.requireAvailableProduct(productId);
        if (quantity < 1 || (long) cart.quantityOf(productId) + quantity > product.stock()) {
            throw new DomainException("Requested cart quantity exceeds available stock");
        }
        cart.addProduct(product, quantity);
        carts.save(cart);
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
        carts.save(cart);
    }

    public void removeProduct(String sessionToken, String productId) {
        ShoppingCart cart = ownCart(sessionToken);
        cart.removeProduct(productId);
        carts.save(cart);
    }

    public void clear(String sessionToken) {
        ShoppingCart cart = ownCart(sessionToken);
        cart.clear();
        carts.save(cart);
    }

    /** The caller's own cart; every customer receives one at registration. */
    ShoppingCart ownCart(String sessionToken) {
        User user = access.requireCustomer(sessionToken);
        return carts.findByOwnerId(user.id())
                .orElseThrow(() -> new DomainException("Cart not found"));
    }

    /** Saves a cart that checkout refreshed or emptied. */
    void save(ShoppingCart cart) {
        carts.save(cart);
    }

    /** Immutable, non-sensitive cart representation; no price may be supplied by CLI. */
    public record CartView(String ownerId, List<CartLine> items, Money total) {
        public CartView {
            items = List.copyOf(items);
        }
    }
}
