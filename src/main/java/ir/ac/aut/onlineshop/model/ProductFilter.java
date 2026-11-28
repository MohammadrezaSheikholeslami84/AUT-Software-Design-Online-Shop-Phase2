package ir.ac.aut.onlineshop.model;

/** All optional. Non-null category must exist; score is an inclusive minimum. */
public record ProductFilter(String categoryId, Money minPrice, Money maxPrice,
                            String brand, Integer minRating, boolean inStockOnly) {
    public ProductFilter {
        if (minPrice != null && maxPrice != null && minPrice.compareTo(maxPrice) > 0) {
            throw new IllegalArgumentException("Minimum price cannot exceed maximum price");
        }
        if (minRating != null && (minRating < 1 || minRating > 5)) {
            throw new IllegalArgumentException("Minimum rating must be between 1 and 5");
        }
        brand = brand == null ? null : brand.trim();
    }

    public static ProductFilter all() {
        return new ProductFilter(null, null, null, null, null, false);
    }
}
