package ir.ac.aut.onlineshop.model;

public final class Category {
    private final String id;
    private final String name;
    private boolean active;

    public Category(String id, String name) {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("Category ID is required");
        }
        this.id = id;
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Category name is required");
        }
        this.name = name.trim();
        active = true;
    }

    public String id() {
        return id;
    }

    public String name() {
        return name;
    }

    public boolean isActive() {
        return active;
    }

    public void deactivate() {
        active = false;
    }
}
