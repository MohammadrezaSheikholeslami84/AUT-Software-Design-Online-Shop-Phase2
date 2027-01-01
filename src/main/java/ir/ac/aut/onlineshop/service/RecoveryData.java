package ir.ac.aut.onlineshop.service;

import ir.ac.aut.onlineshop.model.RecoveryChallenge;
import ir.ac.aut.onlineshop.model.Session;
import ir.ac.aut.onlineshop.model.User;
import java.util.List;

/** Storage operations required by RecoveryService.
 * Lookups return null if absent; lists are immutable snapshots of managed entities.
 * Managed domain entities retain identity and may be changed by their domain methods.
 */
interface RecoveryData {
    void removeChallengesForUser(String userId);
    User findUser(String key);
    List<User> listUsers();
    List<Session> listSessions();
    RecoveryChallenge findChallenge(String key);
    void saveChallenge(RecoveryChallenge value);
}
