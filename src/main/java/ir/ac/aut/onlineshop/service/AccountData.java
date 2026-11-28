package ir.ac.aut.onlineshop.service;

import ir.ac.aut.onlineshop.model.Session;
import ir.ac.aut.onlineshop.model.ShoppingCart;
import ir.ac.aut.onlineshop.model.User;
import java.util.List;

/** Storage operations required by AccountService.
 * Lookups return null if absent; lists are immutable snapshots of managed entities.
 * Managed domain entities retain identity and may be changed by their domain methods.
 */
interface AccountData {
    List<User> listUsers();
    void saveUser(User value);
    Session findSession(String key);
    void saveSession(Session value);
    void saveCart(ShoppingCart value);
}
