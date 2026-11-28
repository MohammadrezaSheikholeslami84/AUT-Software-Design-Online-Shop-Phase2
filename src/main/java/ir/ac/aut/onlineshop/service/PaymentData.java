package ir.ac.aut.onlineshop.service;

import ir.ac.aut.onlineshop.model.PaymentAttempt;
import java.util.List;

/** Storage operations required by PaymentService.
 * Lookups return null if absent; lists are immutable snapshots of managed entities.
 * Managed domain entities retain identity and may be changed by their domain methods.
 */
interface PaymentData {
    PaymentAttempt findPayment(String key);
    List<PaymentAttempt> listPayments();
    void savePayment(PaymentAttempt value);
}
