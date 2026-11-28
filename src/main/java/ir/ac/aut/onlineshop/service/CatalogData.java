package ir.ac.aut.onlineshop.service;

import ir.ac.aut.onlineshop.model.Category;
import ir.ac.aut.onlineshop.model.InventoryChange;
import ir.ac.aut.onlineshop.model.Order;
import ir.ac.aut.onlineshop.model.Product;
import ir.ac.aut.onlineshop.model.Rating;
import ir.ac.aut.onlineshop.model.Review;
import java.util.List;

/** Storage operations required by CatalogService.
 * Lookups return null if absent; lists are immutable snapshots of managed entities.
 * Managed domain entities retain identity and may be changed by their domain methods.
 */
interface CatalogData {
    Category findCategory(String key);
    List<Category> listCategories();
    void saveCategory(Category value);
    Product findProduct(String key);
    List<Product> listProducts();
    void saveProduct(Product value);
    List<Order> listOrders();
    List<Review> listReviews();
    List<Rating> listRatings();
    void appendInventoryChange(InventoryChange change);
}
