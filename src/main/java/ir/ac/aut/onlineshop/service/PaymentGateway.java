package ir.ac.aut.onlineshop.service;

import ir.ac.aut.onlineshop.model.Money;

/** PaymentService depends on this interface rather than the gateway implementation. */
interface PaymentGateway {
    String request(String orderId, Money amount);
    GatewayResult verify(String reference);

    record GatewayResult(boolean settled, boolean approved, Money verifiedAmount) {
    }
}
