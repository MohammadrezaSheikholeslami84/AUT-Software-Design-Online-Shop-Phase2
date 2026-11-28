package ir.ac.aut.onlineshop.model;

import java.time.Instant;
import java.util.List;
import java.util.Objects;

/** Entity with private state. RI: stock >= 0, name nonempty, price nonnegative. */
public final class Product {
    private final String id;
    private final Instant createdAt;
    private String name;
    private String description;
    private Money price;
    private String brand;
    private String categoryId;
    private List<String> imageUrls;
    private int stock;
    private boolean active;

    public Product(String id, ProductDraft draft, Instant createdAt) {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("Product ID is required");
        }
        this.id = id;
        this.createdAt = Objects.requireNonNull(createdAt);
        update(new ProductUpdate(draft.name(), draft.description(), draft.price(),
                draft.brand(), draft.categoryId(), draft.imageUrls()));
        stock = draft.initialStock();
        active = true;
    }

    public String id() {
        return id;
    }

    public String name() {
        return name;
    }

    public String description() {
        return description;
    }

    public Money price() {
        return price;
    }

    public String brand() {
        return brand;
    }

    public String categoryId() {
        return categoryId;
    }

    public List<String> imageUrls() {
        return imageUrls;
    }

    public int stock() {
        return stock;
    }

    public boolean isActive() {
        return active;
    }

    public Instant createdAt() {
        return createdAt;
    }

    public void update(ProductUpdate update) {
        Objects.requireNonNull(update);
        name = update.name();
        description = update.description();
        price = update.price();
        brand = update.brand();
        categoryId = update.categoryId();
        imageUrls = update.imageUrls();
        checkRep();
    }

    public void deactivate() {
        active = false;
    }

    /** REQUIRES: resulting stock >= 0. MODIFIES: stock. EFFECTS: adds delta. */
    public void adjustStock(int delta) {
        long after = (long) stock + delta;
        if (after < 0 || after > Integer.MAX_VALUE) {
            throw new DomainException("Stock adjustment would produce an invalid quantity");
        }
        stock = (int) after;
        checkRep();
    }

    private void checkRep() {
        assert name != null && !name.isBlank();
        assert price != null && price.amount().signum() >= 0;
        assert stock >= 0;
    }
}
