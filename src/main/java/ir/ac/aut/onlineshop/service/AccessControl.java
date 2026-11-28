package ir.ac.aut.onlineshop.service;

import ir.ac.aut.onlineshop.model.DomainException;
import ir.ac.aut.onlineshop.model.Role;
import ir.ac.aut.onlineshop.model.Session;
import ir.ac.aut.onlineshop.model.User;

/** Reusable authorization guard; services never trust an arbitrary user ID from CLI. */
final class AccessControl {
    private final AccessControlData data;

    AccessControl(AccessControlData data) {
        this.data = data;
    }

    User requireAuthenticated(String sessionToken) {
        Session session = data.findSession(sessionToken);
        if (session == null || !session.isActive()) {
            throw new DomainException("Login required");
        }
        User user = data.findUser(session.userId());
        if (user == null || !user.isActive()) {
            throw new DomainException("Account is inactive or unavailable");
        }
        return user;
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
