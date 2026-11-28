package ir.ac.aut.onlineshop.service;

import ir.ac.aut.onlineshop.model.User;
import java.util.Locale;

/** Shared contact matching rule for login and recovery. */
final class ContactDirectory {
    private ContactDirectory() {
    }

    static boolean matches(User user, String contact) {
        String candidate = contact.trim().toLowerCase(Locale.ROOT);
        return (user.email() != null && user.email().toLowerCase(Locale.ROOT).equals(candidate))
                || (user.phone() != null && user.phone().equals(candidate));
    }

}
