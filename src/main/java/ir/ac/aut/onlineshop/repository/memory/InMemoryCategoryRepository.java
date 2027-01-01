package ir.ac.aut.onlineshop.repository.memory;

import ir.ac.aut.onlineshop.model.Category;
import ir.ac.aut.onlineshop.repository.CategoryRepository;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/** Categories keyed by ID. */
public final class InMemoryCategoryRepository implements CategoryRepository {
    private final Map<String, Category> categories = new LinkedHashMap<>();

    @Override
    public Optional<Category> findById(String categoryId) {
        return Optional.ofNullable(categoryId == null ? null : categories.get(categoryId));
    }

    @Override
    public Optional<Category> findByName(String name) {
        if (name == null) {
            return Optional.empty();
        }
        String wanted = name.trim();
        return categories.values().stream()
                .filter(category -> category.name().equalsIgnoreCase(wanted))
                .findFirst();
    }

    @Override
    public List<Category> findAll() {
        return List.copyOf(categories.values());
    }

    @Override
    public void save(Category category) {
        Objects.requireNonNull(category, "category");
        categories.put(category.id(), category);
    }
}
