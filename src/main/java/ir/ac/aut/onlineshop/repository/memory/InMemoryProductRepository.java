package ir.ac.aut.onlineshop.repository.memory;

import ir.ac.aut.onlineshop.model.Product;
import ir.ac.aut.onlineshop.model.ProductFilter;
import ir.ac.aut.onlineshop.repository.ProductRepository;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/** Products keyed by ID, with keyword and attribute queries. */
public final class InMemoryProductRepository implements ProductRepository {
    private final Map<String, Product> products = new LinkedHashMap<>();

    @Override
    public Optional<Product> findById(String productId) {
        return Optional.ofNullable(productId == null ? null : products.get(productId));
    }

    @Override
    public List<Product> findAll() {
        return List.copyOf(products.values());
    }

    @Override
    public List<Product> findByKeyword(String keyword) {
        String query = keyword == null ? "" : keyword.trim().toLowerCase(Locale.ROOT);
        return products.values().stream()
                .filter(p -> (p.name() + " " + p.description() + " " + p.brand())
                        .toLowerCase(Locale.ROOT).contains(query))
                .toList();
    }

    @Override
    public List<Product> findMatching(ProductFilter criteria) {
        Objects.requireNonNull(criteria, "criteria");
        return products.values().stream()
                .filter(p -> criteria.categoryId() == null
                        || criteria.categoryId().equals(p.categoryId()))
                .filter(p -> criteria.minPrice() == null
                        || p.price().compareTo(criteria.minPrice()) >= 0)
                .filter(p -> criteria.maxPrice() == null
                        || p.price().compareTo(criteria.maxPrice()) <= 0)
                .filter(p -> criteria.brand() == null || criteria.brand().isBlank()
                        || p.brand().equalsIgnoreCase(criteria.brand()))
                .filter(p -> !criteria.inStockOnly() || p.stock() > 0)
                .toList();
    }

    @Override
    public void save(Product product) {
        Objects.requireNonNull(product, "product");
        products.put(product.id(), product);
    }
}
