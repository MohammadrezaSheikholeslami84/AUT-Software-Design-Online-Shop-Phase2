package ir.ac.aut.onlineshop.repository.memory;

import ir.ac.aut.onlineshop.model.User;
import ir.ac.aut.onlineshop.repository.UserRepository;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/** Users keyed by ID, searched by contact details. */
public final class InMemoryUserRepository implements UserRepository {
    private final Map<String, User> users = new LinkedHashMap<>();

    @Override
    public Optional<User> findById(String userId) {
        return Optional.ofNullable(userId == null ? null : users.get(userId));
    }

    @Override
    public Optional<User> findByEmail(String email) {
        if (email == null || email.isBlank()) {
            return Optional.empty();
        }
        String wanted = email.trim();
        return users.values().stream()
                .filter(user -> user.email() != null && user.email().equalsIgnoreCase(wanted))
                .findFirst();
    }

    @Override
    public Optional<User> findByPhone(String phone) {
        if (phone == null || phone.isBlank()) {
            return Optional.empty();
        }
        String wanted = phone.trim();
        return users.values().stream()
                .filter(user -> wanted.equals(user.phone()))
                .findFirst();
    }

    @Override
    public Optional<User> findByContact(String emailOrPhone) {
        if (emailOrPhone == null) {
            return Optional.empty();
        }
        String candidate = emailOrPhone.trim().toLowerCase(Locale.ROOT);
        return users.values().stream()
                .filter(user -> (user.email() != null
                        && user.email().toLowerCase(Locale.ROOT).equals(candidate))
                        || (user.phone() != null && user.phone().equals(candidate)))
                .findFirst();
    }

    @Override
    public void save(User user) {
        Objects.requireNonNull(user, "user");
        users.put(user.id(), user);
    }
}
