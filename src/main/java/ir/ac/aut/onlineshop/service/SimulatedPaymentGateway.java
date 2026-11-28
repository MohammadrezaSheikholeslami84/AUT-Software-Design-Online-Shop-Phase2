package ir.ac.aut.onlineshop.service;

import ir.ac.aut.onlineshop.model.DomainException;
import ir.ac.aut.onlineshop.model.Money;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * Local test double: there is no external payment provider in the assignment.
 * ONLY the simulator, not PaymentService, can supply a settlement result.
 */
public final class SimulatedPaymentGateway implements PaymentGateway {
    private final Map<String, Money> requested = new LinkedHashMap<>();
    private final Map<String, GatewayResult> results = new LinkedHashMap<>();

    @Override
    public String request(String orderId, Money amount) {
        Objects.requireNonNull(orderId);
        Objects.requireNonNull(amount);
        String reference = UUID.randomUUID().toString();
        requested.put(reference, amount);
        return reference;
    }

    @Override
    public GatewayResult verify(String reference) {
        if (!requested.containsKey(reference)) {
            throw new DomainException("Unknown payment reference");
        }
        return results.getOrDefault(reference, new GatewayResult(false, false, Money.ZERO));
    }

    /** Simulate a trusted sandbox gateway result, not a customer-entered payment amount. */
    public void simulateSettlement(String reference, boolean approved) {
        simulateSettlementWithAmount(reference, approved, requestedAmount(reference));
    }

    /** Used to test rejection of forged/incorrect gateway amounts. */
    public void simulateSettlementWithAmount(String reference, boolean approved, Money amount) {
        requestedAmount(reference);
        if (results.containsKey(reference)) {
            throw new DomainException("Gateway reference has already been settled");
        }
        results.put(reference, new GatewayResult(true, approved, Objects.requireNonNull(amount)));
    }

    private Money requestedAmount(String reference) {
        Money amount = requested.get(reference);
        if (amount == null) {
            throw new DomainException("Unknown payment reference");
        }
        return amount;
    }
}
