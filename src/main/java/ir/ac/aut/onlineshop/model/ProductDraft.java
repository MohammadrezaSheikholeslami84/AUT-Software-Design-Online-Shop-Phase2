package ir.ac.aut.onlineshop.model;

import java.util.List;
import java.util.Objects;

/** Value object for administrator-supplied product information. */
public record ProductDraft(String name, String description, Money price, String brand,
                           String categoryId, List<String> imageUrls, int initialStock) {
    public ProductDraft {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Product name is required");
        }
        Objects.requireNonNull(price, "price");
        if (categoryId == null || categoryId.isBlank()) {
            throw new IllegalArgumentException("Product category is required");
        }
        if (initialStock < 0) {
            throw new IllegalArgumentException("Stock cannot be negative");
        }
        name = name.trim();
        description = description == null ? "" : description.trim();
        brand = brand == null ? "" : brand.trim();
        imageUrls = List.copyOf(Objects.requireNonNull(imageUrls));
    }
}
