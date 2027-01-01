package ir.ac.aut.onlineshop.repository.memory;

import ir.ac.aut.onlineshop.model.Session;
import ir.ac.aut.onlineshop.repository.SessionRepository;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/** Sessions keyed by token. */
public final class InMemorySessionRepository implements SessionRepository {
    private final Map<String, Session> sessions = new LinkedHashMap<>();

    @Override
    public Optional<Session> findByToken(String token) {
        return Optional.ofNullable(token == null ? null : sessions.get(token));
    }

    @Override
    public List<Session> findByUserId(String userId) {
        return sessions.values().stream()
                .filter(session -> session.userId().equals(userId))
                .toList();
    }

    @Override
    public void save(Session session) {
        Objects.requireNonNull(session, "session");
        sessions.put(session.token(), session);
    }
}
