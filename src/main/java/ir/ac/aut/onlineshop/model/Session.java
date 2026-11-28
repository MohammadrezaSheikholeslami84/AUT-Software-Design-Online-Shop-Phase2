package ir.ac.aut.onlineshop.model;

import java.time.Instant;
import java.util.Objects;

public final class Session {
    private final String token;
    private final String userId;
    private final Instant createdAt;
    private boolean active;

    public Session(String token, String userId, Instant createdAt) {
        if (token == null || token.isBlank() || userId == null || userId.isBlank()) {
            throw new IllegalArgumentException("Session token and user ID are required");
        }
        this.token = token;
        this.userId = userId;
        this.createdAt = Objects.requireNonNull(createdAt);
        active = true;
    }

    public String token() {
        return token;
    }

    public String userId() {
        return userId;
    }

    public Instant createdAt() {
        return createdAt;
    }

    public boolean isActive() {
        return active;
    }

    public void invalidate() {
        active = false;
    }
}
