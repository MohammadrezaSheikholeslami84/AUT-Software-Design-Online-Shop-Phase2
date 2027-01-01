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
import ir.ac.aut.onlineshop.repository.CategoryRepository;
import ir.ac.aut.onlineshop.repository.InventoryChangeRepository;
import ir.ac.aut.onlineshop.repository.OrderRepository;
import ir.ac.aut.onlineshop.repository.ProductRepository;
import ir.ac.aut.onlineshop.repository.RatingRepository;
import ir.ac.aut.onlineshop.repository.ReviewRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/** Read-only public catalog plus restricted administrator operations. */
public final class CatalogService {
    private static final int MAX_SEARCH_LENGTH = 100;
    private final CategoryRepository categories;
    private final ProductRepository products;
    private final RatingRepository ratings;
    private final ReviewRepository reviews;
    private final OrderRepository orders;
    private final InventoryChangeRepository inventoryChanges;
    private final Clock clock;
    private final AccessControl access;
    private final ProductSorter sorter;

    public CatalogService(CategoryRepository categories, ProductRepository products,
                          RatingRepository ratings, ReviewRepository reviews,
                          OrderRepository orders, InventoryChangeRepository inventoryChanges,
                          Clock clock, AccessControl access, ProductSorter sorter) {
        this.categories = Objects.requireNonNull(categories, "categories");
        this.products = Objects.requireNonNull(products, "products");
        this.ratings = Objects.requireNonNull(ratings, "ratings");
        this.reviews = Objects.requireNonNull(reviews, "reviews");
        this.orders = Objects.requireNonNull(orders, "orders");
        this.inventoryChanges = Objects.requireNonNull(inventoryChanges, "inventoryChanges");
        this.clock = Objects.requireNonNull(clock, "clock");
        this.access = Objects.requireNonNull(access, "access");
        this.sorter = Objects.requireNonNull(sorter, "sorter");
    }

    public String createCategory(String administratorToken, String name) {
        access.requireAdministrator(administratorToken);
        if (name != null && categories.findByName(name).isPresent()) {
            throw new DomainException("Category name already exists");
        }
        Category category = new Category(UUID.randomUUID().toString(), name);
        categories.save(category);
        return category.id();
    }

    public void deactivateCategory(String administratorToken, String categoryId) {
        access.requireAdministrator(administratorToken);
        Category category = requireCategory(categoryId);
        category.deactivate();
        categories.save(category);
    }

    public List<CategoryView> activeCategories() {
        return categories.findAll().stream().filter(Category::isActive)
                .map(c -> new CategoryView(c.id(), c.name())).toList();
    }

    public String createProduct(String administratorToken, ProductDraft draft) {
        String actor = access.requireAdministrator(administratorToken).id();
        Objects.requireNonNull(draft);
        requireActiveCategory(draft.categoryId());
        Product product = new Product(UUID.randomUUID().toString(), draft, clock.instant());
        products.save(product);
        inventoryChanges.append(new InventoryChange(UUID.randomUUID().toString(),
                product.id(), product.stock(), product.stock(), InventoryChangeReason.CREATE_PRODUCT,
                actor, clock.instant()));
        return product.id();
    }

    public void editProduct(String administratorToken, String productId, ProductUpdate update) {
        access.requireAdministrator(administratorToken);
        Objects.requireNonNull(update);
        requireActiveCategory(update.categoryId());
        Product product = requireProduct(productId);
        product.update(update);
        products.save(product);
    }

    public void deactivateProduct(String administratorToken, String productId) {
        access.requireAdministrator(administratorToken);
        Product product = requireProduct(productId);
        product.deactivate();
        products.save(product);
    }

    public ProductView productDetails(String productId) {
        Product product = requireProduct(productId);
        if (!isPublished(product)) {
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
        return products.findByKeyword(term).stream().filter(this::isPublished)
                .map(this::project).toList();
    }

    public List<ProductView> filter(ProductFilter criteria) {
        Objects.requireNonNull(criteria);
        if (criteria.categoryId() != null) {
            requireActiveCategory(criteria.categoryId());
        }
        return products.findMatching(criteria).stream().filter(this::isPublished)
                .map(this::project)
                .filter(p -> criteria.minRating() == null
                        || p.averageRating() >= criteria.minRating())
                .toList();
    }

    public List<ProductView> sort(List<ProductView> products, SortOption option) {
        return sorter.sort(products, option);
    }

    public List<ProductView> allForAdministrator(String administratorToken) {
        access.requireAdministrator(administratorToken);
        return products.findAll().stream().map(this::project).toList();
    }

    /** The single rule for "this product exists", shared by every service. */
    Product requireProduct(String productId) {
        return products.findById(productId)
                .orElseThrow(() -> new DomainException("Product not found"));
    }

    /** The single rule for "this product can be bought", shared by cart, order and stock. */
    Product requireAvailableProduct(String productId) {
        Product product = requireProduct(productId);
        if (!isPublished(product)) {
            throw new DomainException("Product is not available for purchase");
        }
        return product;
    }

    private boolean isPublished(Product product) {
        return product.isActive() && requireCategory(product.categoryId()).isActive();
    }

    private Category requireActiveCategory(String categoryId) {
        Category category = requireCategory(categoryId);
        if (!category.isActive()) {
            throw new DomainException("Category is inactive");
        }
        return category;
    }

    private Category requireCategory(String categoryId) {
        return categories.findById(categoryId)
                .orElseThrow(() -> new DomainException("Category not found"));
    }

    private ProductView project(Product product) {
        Category category = requireCategory(product.categoryId());
        double average = ratings.findByProductId(product.id()).stream()
                .mapToInt(Rating::score).average().orElse(0);
        long reviewCount = reviews.countByProductId(product.id());
        long sold = orders.findByStatus(OrderStatus.PAID).stream()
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
