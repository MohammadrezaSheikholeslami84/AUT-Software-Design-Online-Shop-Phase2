package ir.ac.aut.onlineshop.service;

import ir.ac.aut.onlineshop.model.DomainException;
import ir.ac.aut.onlineshop.model.InventoryChangeReason;
import ir.ac.aut.onlineshop.model.Money;
import ir.ac.aut.onlineshop.model.Order;
import ir.ac.aut.onlineshop.model.OrderStatus;
import ir.ac.aut.onlineshop.model.PaymentAttempt;
import ir.ac.aut.onlineshop.model.PaymentStatus;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Gateway verification, exact amount matching and idempotent confirmation. */
public final class PaymentService {
    private final PaymentData data;
    private final Clock clock;
    private final OrderService orders;
    private final InventoryService inventory;
    private final PaymentGateway gateway;

    PaymentService(PaymentData data, Clock clock, OrderService orders,
                   InventoryService inventory, PaymentGateway gateway) {
        this.data = data;
        this.clock = clock;
        this.orders = orders;
        this.inventory = inventory;
        this.gateway = gateway;
    }

    /** REQUIRES: owned pending order; EFFECTS: request to gateway for server-calculated amount. */
    public PaymentView requestPayment(String sessionToken, String orderId) {
        Order order = orders.ownOrder(sessionToken, orderId);
        if (order.status() != OrderStatus.PENDING_PAYMENT) {
            throw new DomainException("Only an unpaid confirmed order can be paid");
        }
        for (PaymentAttempt payment : data.listPayments()) {
            if (payment.orderId().equals(orderId) && payment.status() == PaymentStatus.PENDING) {
                return project(payment);
            }
        }
        boolean reservedForRequest = !order.isStockReserved();
        if (reservedForRequest) {
            inventory.reserve(order);
        }
        String reference;
        try {
            reference = gateway.request(order.id(), order.amount());
            if (data.findPayment(reference) != null) {
                throw new DomainException("Gateway returned a duplicate payment reference");
            }
        } catch (RuntimeException rejection) {
            if (reservedForRequest) {
                inventory.release(order, InventoryChangeReason.FAILED_PAYMENT_RELEASE);
            }
            throw rejection;
        }
        PaymentAttempt payment = new PaymentAttempt(UUID.randomUUID().toString(), order.id(), reference,
                order.amount(), clock.instant());
        data.savePayment(payment);
        return project(payment);
    }

    /**
     * A system-side callback: no client amount or success flag is accepted.
     * Repeated confirmation is idempotent. Failed verification releases stock.
     */
    public PaymentView verifyGatewayResult(String gatewayReference) {
        PaymentAttempt payment = data.findPayment(gatewayReference);
        if (payment == null) {
            throw new DomainException("Unknown payment attempt");
        }
        if (payment.status() != PaymentStatus.PENDING) {
            return project(payment);
        }
        PaymentGateway.GatewayResult verification = gateway.verify(gatewayReference);
        if (!verification.settled()) {
            return project(payment);
        }
        if (verification.approved() && verification.verifiedAmount() == null) {
            throw new DomainException("Gateway approval is missing the verified amount");
        }
        Order order = orders.requireOrder(payment.orderId());
        boolean verified = verification.approved()
                && verification.verifiedAmount().equals(order.amount())
                && payment.requestedAmount().equals(order.amount())
                && order.status() == OrderStatus.PENDING_PAYMENT && order.isStockReserved();
        if (!verified) {
            // Releasing stock is part of handling a failed settlement. If it fails,
            // leave the attempt PENDING instead of recording a partial transition.
            inventory.release(order, InventoryChangeReason.FAILED_PAYMENT_RELEASE);
            payment.finish(PaymentStatus.FAILED);
            return project(payment);
        }
        order.markPaid();
        payment.finish(PaymentStatus.SUCCEEDED);
        return project(payment);
    }

    /** Re-check a trusted gateway result without accepting any customer-supplied amount. */
    public PaymentView refreshMyPayment(
            String sessionToken, String orderId, String gatewayReference) {
        orders.ownOrder(sessionToken, orderId);
        PaymentAttempt attempt = data.findPayment(gatewayReference);
        if (attempt == null || !attempt.orderId().equals(orderId)) {
            throw new DomainException("Payment reference does not belong to this order");
        }
        return verifyGatewayResult(gatewayReference);
    }

    public List<PaymentView> paymentHistory(String sessionToken, String orderId) {
        orders.ownOrder(sessionToken, orderId);
        return data.listPayments().stream().filter(p -> p.orderId().equals(orderId))
                .map(this::project).toList();
    }

    private PaymentView project(PaymentAttempt payment) {
        return new PaymentView(payment.id(), payment.orderId(), payment.gatewayReference(),
                payment.requestedAmount(), payment.status(), payment.createdAt());
    }

    public record PaymentView(String id, String orderId, String gatewayReference,
                              Money amount, PaymentStatus status, Instant createdAt) {
    }
}
