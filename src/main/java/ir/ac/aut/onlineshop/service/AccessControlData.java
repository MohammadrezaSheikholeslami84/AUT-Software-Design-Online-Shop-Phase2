package ir.ac.aut.onlineshop.service;

import ir.ac.aut.onlineshop.model.Session;
import ir.ac.aut.onlineshop.model.User;

/** Storage operations required by AccessControl.
 * Lookups return null if absent; lists are immutable snapshots of managed entities.
 * Managed domain entities retain identity and may be changed by their domain methods.
 */
interface AccessControlData {
    User findUser(String key);
    Session findSession(String key);
}
