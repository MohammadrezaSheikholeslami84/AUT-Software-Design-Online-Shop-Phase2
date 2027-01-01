package ir.ac.aut.onlineshop.repository;

import ir.ac.aut.onlineshop.model.Product;
import ir.ac.aut.onlineshop.model.ProductFilter;
import java.util.List;
import java.util.Optional;

/** Access to products. Shared rules: see {@code package-info}. */
public interface ProductRepository {
    /**
     * Used by: US09 details, US15-US17 cart, US20 checkout, US29 stock, US30-US31, US34-US35.
     * Input: a product ID. Returns the product, active or not, or empty.
     * Throws DataAccessException when the lookup cannot complete.
     */
    Optional<Product> findById(String productId);

    /**
     * Used by: US08 browsing, US12 sorting, US28 inventory, administrator product list.
     * Returns every product, active or not, in creation order, or an empty list.
     * Throws DataAccessException when the lookup cannot complete.
     */
    List<Product> findAll();

    /**
     * Used by: US10 search.
     * Input: a keyword; letter case and surrounding spaces are ignored, and an empty keyword
     * matches every product. Returns products whose name, description or brand contain it,
     * active or not, in creation order. Throws DataAccessException on failure.
     */
    List<Product> findByKeyword(String keyword);

    /**
     * Used by: US11 filtering, US14 products of a category.
     * Input: non-null criteria. Applies only the stored product attributes: category ID,
     * price range (inclusive), brand (case-insensitive; blank means any) and in-stock.
     * Minimum rating is not a product attribute and is ignored here. Returns matching
     * products, active or not, in creation order. Throws DataAccessException on failure.
     */
    List<Product> findMatching(ProductFilter criteria);

    /**
     * Used by: US29 stock changes, US20/US24 reservation and release, US33-US35.
     * Input: a non-null product. After it returns, every lookup observes its state.
     * Throws DataAccessException when the write fails.
     */
    void save(Product product);
}
