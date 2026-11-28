package ir.ac.aut.onlineshop.model;

import java.util.List;
import java.util.Objects;

/** Product metadata update; inventory changes are audited separately. */
public record ProductUpdate(String name, String description, Money price, String brand,
                            String categoryId, List<String> imageUrls) {
    public ProductUpdate {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Product name is required");
        }
        Objects.requireNonNull(price, "price");
        if (categoryId == null || categoryId.isBlank()) {
            throw new IllegalArgumentException("Product category is required");
        }
        name = name.trim();
        description = description == null ? "" : description.trim();
        brand = brand == null ? "" : brand.trim();
        imageUrls = List.copyOf(Objects.requireNonNull(imageUrls));
    }
}
