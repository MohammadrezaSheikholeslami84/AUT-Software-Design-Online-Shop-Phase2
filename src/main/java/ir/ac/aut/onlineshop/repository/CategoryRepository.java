package ir.ac.aut.onlineshop.repository;

import ir.ac.aut.onlineshop.model.Category;
import java.util.List;
import java.util.Optional;

/** Access to product categories. Shared rules: see {@code package-info}. */
public interface CategoryRepository {
    /**
     * Used by: US08-US14 (category of each product), US33-US34 (category checks).
     * Input: a category ID. Returns the category, active or not, or empty.
     * Throws DataAccessException when the lookup cannot complete.
     */
    Optional<Category> findById(String categoryId);

    /**
     * Used by: administrator category creation (unique names).
     * Input: a name; surrounding spaces and letter case are ignored.
     * Returns the category with that name, or empty. Throws DataAccessException on failure.
     */
    Optional<Category> findByName(String name);

    /**
     * Used by: US13 listing categories.
     * Returns every category, active or not, in creation order, or an empty list.
     * Throws DataAccessException when the lookup cannot complete.
     */
    List<Category> findAll();

    /**
     * Used by: category creation and deactivation.
     * Input: a non-null category. After it returns, findById, findByName and findAll
     * observe its state. Throws DataAccessException when the write fails.
     */
    void save(Category category);
}
