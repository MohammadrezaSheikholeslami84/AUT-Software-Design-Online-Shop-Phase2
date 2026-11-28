package ir.ac.aut.onlineshop.service;

import ir.ac.aut.onlineshop.model.Category;
import ir.ac.aut.onlineshop.model.DomainException;
import ir.ac.aut.onlineshop.model.InventoryChange;
import ir.ac.aut.onlineshop.model.InventoryChangeReason;
import ir.ac.aut.onlineshop.model.Money;
import ir.ac.aut.onlineshop.model.OrderLine;
import ir.ac.aut.onlineshop.model.OrderStatus;
import ir.ac.aut.onlineshop.model.Product;
import ir.ac.aut.onlineshop.model.ProductDraft;
import ir.ac.aut.onlineshop.model.ProductFilter;
import ir.ac.aut.onlineshop.model.ProductUpdate;
import ir.ac.aut.onlineshop.model.Rating;
import ir.ac.aut.onlineshop.model.SortOption;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.time.Clock;
import java.util.UUID;

/** Read-only public catalog plus restricted administrator operations. */
public final class CatalogService {
    private static final int MAX_SEARCH_LENGTH = 100;
    private final CatalogData data;
    private final Clock clock;
    private final AccessControl access;

    CatalogService(CatalogData data, Clock clock, AccessControl access) {
        this.data = data;
        this.clock = clock;
        this.access = access;
    }

    public String createCategory(String administratorToken, String name) {
        access.requireAdministrator(administratorToken);
        if (name != null && data.listCategorys().stream()
                .anyMatch(category -> category.name().equalsIgnoreCase(name.trim()))) {
            throw new DomainException("Category name already exists");
        }
        Category category = new Category(UUID.randomUUID().toString(), name);
        data.saveCategory(category);
        return category.id();
    }

    public void deactivateCategory(String administratorToken, String categoryId) {
        access.requireAdministrator(administratorToken);
        requireCategory(categoryId).deactivate();
    }

    public List<CategoryView> activeCategories() {
        return data.listCategorys().stream().filter(Category::isActive)
                .map(c -> new CategoryView(c.id(), c.name())).toList();
    }

    public String createProduct(String administratorToken, ProductDraft draft) {
        String actor = access.requireAdministrator(administratorToken).id();
        Objects.requireNonNull(draft);
        requireActiveCategory(draft.categoryId());
        Product product = new Product(UUID.randomUUID().toString(), draft, clock.instant());
        data.saveProduct(product);
        data.appendInventoryChange(new InventoryChange(UUID.randomUUID().toString(), product.id(), product.stock(),
                product.stock(), InventoryChangeReason.CREATE_PRODUCT, actor,
                clock.instant()));
        return product.id();
    }

    public void editProduct(String administratorToken, String productId, ProductUpdate update) {
        access.requireAdministrator(administratorToken);
        Objects.requireNonNull(update);
        requireActiveCategory(update.categoryId());
        requireProduct(productId).update(update);
    }

    public void deactivateProduct(String administratorToken, String productId) {
        access.requireAdministrator(administratorToken);
        requireProduct(productId).deactivate();
    }

    public ProductView productDetails(String productId) {
        Product product = requireProduct(productId);
        if (!product.isActive() || !requireCategory(product.categoryId()).isActive()) {
            throw new DomainException("Product is inactive");
        }
        return project(product);
    }

    public ProductView administrativeDetails(String administratorToken, String productId) {
        access.requireAdministrator(administratorToken);
        return project(requireProduct(productId));
    }

    public List<ProductView> browse() {
        return search("");
    }

    public List<ProductView> productsInCategory(String categoryId) {
        requireActiveCategory(categoryId);
        return filter(new ProductFilter(categoryId, null, null, null, null, false));
    }

    public List<ProductView> search(String term) {
        if (term == null || term.length() > MAX_SEARCH_LENGTH) {
            throw new IllegalArgumentException("Search text must contain at most 100 characters");
        }
        String query = term.trim().toLowerCase(Locale.ROOT);
        return data.listProducts().stream().filter(Product::isActive)
                .filter(p -> requireCategory(p.categoryId()).isActive())
                .filter(p -> (p.name() + " " + p.description() + " " + p.brand())
                        .toLowerCase(Locale.ROOT).contains(query))
                .map(this::project).toList();
    }

    public List<ProductView> filter(ProductFilter criteria) {
        Objects.requireNonNull(criteria);
        if (criteria.categoryId() != null) {
            requireActiveCategory(criteria.categoryId());
        }
        return data.listProducts().stream().filter(Product::isActive)
                .filter(p -> requireCategory(p.categoryId()).isActive())
                .filter(p -> criteria.categoryId() == null
                        || criteria.categoryId().equals(p.categoryId()))
                .filter(p -> criteria.minPrice() == null
                        || p.price().compareTo(criteria.minPrice()) >= 0)
                .filter(p -> criteria.maxPrice() == null
                        || p.price().compareTo(criteria.maxPrice()) <= 0)
                .filter(p -> criteria.brand() == null || criteria.brand().isBlank()
                        || p.brand().equalsIgnoreCase(criteria.brand()))
                .filter(p -> !criteria.inStockOnly() || p.stock() > 0)
                .map(this::project)
                .filter(p -> criteria.minRating() == null
                        || p.averageRating() >= criteria.minRating())
                .toList();
    }

    public List<ProductView> sort(List<ProductView> products, SortOption option) {
        Objects.requireNonNull(products);
        Objects.requireNonNull(option);
        Comparator<ProductView> comparator = switch (option) {
            case PRICE_ASCENDING -> Comparator.comparing(ProductView::price);
            case PRICE_DESCENDING -> Comparator.comparing(ProductView::price).reversed();
            case NEWEST -> Comparator.comparing(ProductView::createdAt).reversed();
            case MOST_POPULAR -> Comparator.comparingLong(ProductView::unitsSold).reversed();
            case HIGHEST_RATED -> Comparator.comparingDouble(ProductView::averageRating).reversed();
        };
        List<ProductView> sorted = new ArrayList<>(products);
        sorted.sort(comparator.thenComparing(ProductView::id));
        return List.copyOf(sorted);
    }

    public List<ProductView> allForAdministrator(String administratorToken) {
        access.requireAdministrator(administratorToken);
        return data.listProducts().stream().map(this::project).toList();
    }

    Product requireProduct(String productId) {
        Product product = data.findProduct(productId);
        if (product == null) {
            throw new DomainException("Product not found");
        }
        return product;
    }

    Product requireAvailableProduct(String productId) {
        Product product = requireProduct(productId);
        if (!product.isActive() || !requireCategory(product.categoryId()).isActive()) {
            throw new DomainException("Product is not available for purchase");
        }
        return product;
    }

    private Category requireActiveCategory(String categoryId) {
        Category category = requireCategory(categoryId);
        if (!category.isActive()) {
            throw new DomainException("Category is inactive");
        }
        return category;
    }

    private Category requireCategory(String categoryId) {
        Category category = data.findCategory(categoryId);
        if (category == null) {
            throw new DomainException("Category not found");
        }
        return category;
    }

    private ProductView project(Product product) {
        Category category = requireCategory(product.categoryId());
        List<Rating> productRatings = data.listRatings().stream()
                .filter(r -> r.productId().equals(product.id())).toList();
        double average = productRatings.stream().mapToInt(Rating::score).average().orElse(0);
        long reviewCount = data.listReviews().stream()
                .filter(r -> r.productId().equals(product.id())).count();
        long sold = data.listOrders().stream().filter(o -> o.status() == OrderStatus.PAID)
                .flatMap(o -> o.lines().stream())
                .filter(line -> line.productId().equals(product.id()))
                .mapToLong(OrderLine::quantity).sum();
        return new ProductView(product.id(), product.name(), product.description(), product.price(),
                product.brand(), new CategoryView(category.id(), category.name()),
                product.imageUrls(),
                product.stock(), product.isActive(), average, reviewCount, sold,
                product.createdAt());
    }

    public record CategoryView(String id, String name) {
    }

    public record ProductView(String id, String name, String description, Money price,
                              String brand, CategoryView category, List<String> imageUrls,
                              int stock, boolean active, double averageRating,
                              long reviewCount, long unitsSold, Instant createdAt) {
        public ProductView {
            imageUrls = List.copyOf(imageUrls);
        }
    }
}
