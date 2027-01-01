package ir.ac.aut.onlineshop.service;

import ir.ac.aut.onlineshop.model.DomainException;
import ir.ac.aut.onlineshop.model.Role;
import ir.ac.aut.onlineshop.model.Session;
import ir.ac.aut.onlineshop.model.User;
import ir.ac.aut.onlineshop.repository.SessionRepository;
import ir.ac.aut.onlineshop.repository.UserRepository;
import java.util.Objects;

/**
 * Shared authorization rules used by every service. A session token, never a user ID sent
 * by the controller, identifies the caller.
 */
public final class AccessControl {
    private final UserRepository users;
    private final SessionRepository sessions;

    public AccessControl(UserRepository users, SessionRepository sessions) {
        this.users = Objects.requireNonNull(users, "users");
        this.sessions = Objects.requireNonNull(sessions, "sessions");
    }

    User requireAuthenticated(String sessionToken) {
        Session session = sessions.findByToken(sessionToken)
                .filter(Session::isActive)
                .orElseThrow(() -> new DomainException("Login required"));
        return users.findById(session.userId())
                .filter(User::isActive)
                .orElseThrow(() -> new DomainException("Account is inactive or unavailable"));
    }

    User requireCustomer(String sessionToken) {
        User user = requireAuthenticated(sessionToken);
        if (user.role() != Role.CUSTOMER) {
            throw new DomainException("Customer access required");
        }
        return user;
    }

    User requireAdministrator(String sessionToken) {
        User user = requireAuthenticated(sessionToken);
        if (user.role() != Role.ADMINISTRATOR) {
            throw new DomainException("Administrator access required");
        }
        return user;
    }

    User requireOwner(String sessionToken, String customerId) {
        User user = requireCustomer(sessionToken);
        if (!user.id().equals(customerId)) {
            throw new DomainException("You may access only your own resources");
        }
        return user;
    }
}
