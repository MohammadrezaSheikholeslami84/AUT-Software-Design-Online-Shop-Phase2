package ir.ac.aut.onlineshop.service;

import ir.ac.aut.onlineshop.model.SortOption;
import ir.ac.aut.onlineshop.service.CatalogService.ProductView;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** Executes a registered sorting policy without knowing its implementation. */
public final class ProductSorter {
    private final Map<SortOption, Comparator<ProductView>> policies;

    public ProductSorter(Map<SortOption, Comparator<ProductView>> policies) {
        this.policies = Map.copyOf(policies);
    }

    public List<ProductView> sort(List<ProductView> products, SortOption option) {
        Objects.requireNonNull(products);
        Objects.requireNonNull(option);
        Comparator<ProductView> policy = policies.get(option);
        if (policy == null) {
            throw new IllegalArgumentException("Unsupported sort option: " + option);
        }
        List<ProductView> sorted = new ArrayList<>(products);
        sorted.sort(policy.thenComparing(ProductView::id));
        return List.copyOf(sorted);
    }
}
