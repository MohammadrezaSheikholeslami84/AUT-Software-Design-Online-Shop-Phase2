package ir.ac.aut.onlineshop.service;

import ir.ac.aut.onlineshop.model.Money;

/** PaymentService depends on this interface rather than the gateway implementation. */
public interface PaymentGateway {
    /** Creates a new unique reference for a non-null order ID and amount. */
    String request(String orderId, Money amount);
    /** Unknown references throw DomainException; pending results are not approved.
     * Settled results report the amount supplied by the gateway; repeat reads are stable.
     */
    GatewayResult verify(String reference);

    record GatewayResult(boolean settled, boolean approved, Money verifiedAmount) {
    }
}
