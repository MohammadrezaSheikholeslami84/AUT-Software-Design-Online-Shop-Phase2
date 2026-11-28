package ir.ac.aut.onlineshop.model;

import java.time.Instant;
import java.util.Objects;

/** Immutable entity: a review is identified by its stable review ID, not its wording. */
public final class Review {
    public static final int MAX_REVIEW_LENGTH = 1000;
    private final String id;
    private final String productId;
    private final String authorId;
    private final String text;
    private final Instant createdAt;

    public Review(String id, String productId, String authorId, String text, Instant createdAt) {
        if (id == null || id.isBlank() || productId == null || productId.isBlank()
                || authorId == null || authorId.isBlank() || createdAt == null) {
            throw new IllegalArgumentException("Review identity and author are required");
        }
        if (text == null || text.isBlank() || text.length() > MAX_REVIEW_LENGTH) {
            throw new IllegalArgumentException(
                    "Review length must be between 1 and 1000 characters");
        }
        this.id = id;
        this.productId = productId;
        this.authorId = authorId;
        this.text = text.trim();
        this.createdAt = createdAt;
    }

    public String id() {
        return id;
    }

    public String productId() {
        return productId;
    }

    public String authorId() {
        return authorId;
    }

    public String text() {
        return text;
    }

    public Instant createdAt() {
        return createdAt;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        return other instanceof Review review && id.equals(review.id);
    }

    @Override
    public int hashCode() {
        return id.hashCode();
    }

    @Override
    public String toString() {
        return "Review[id=" + id + ", productId=" + productId + ", text=" + text + "]";
    }
}
