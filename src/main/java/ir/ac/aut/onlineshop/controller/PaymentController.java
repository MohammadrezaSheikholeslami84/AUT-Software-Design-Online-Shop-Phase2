package ir.ac.aut.onlineshop.controller;

import ir.ac.aut.onlineshop.service.PaymentService;
import ir.ac.aut.onlineshop.service.SimulatedPaymentGateway;
import java.io.IOException;
import java.util.Optional;

/** US23-US25: payment requests, sandbox settlement and payment history. */
final class PaymentController {
    private final PaymentService payments;
    private final Optional<SimulatedPaymentGateway> sandboxGateway;
    private final Terminal terminal;

    PaymentController(PaymentService payments, Optional<SimulatedPaymentGateway> sandboxGateway,
                      Terminal terminal) {
        this.payments = payments;
        this.sandboxGateway = sandboxGateway;
        this.terminal = terminal;
    }

    void show(String sessionToken) throws IOException {
        System.out.println("Payment: 1 Request/simulate | 2 Refresh existing gateway result");
        switch (terminal.ask("Choice")) {
            case "1" -> requestPayment(sessionToken);
            case "2" -> {
                String orderId = terminal.ask("Your order ID");
                String reference = terminal.ask("Existing gateway reference");
                System.out.println("Verified outcome: " + payments
                        .refreshMyPayment(sessionToken, orderId, reference).status());
            }
            default -> System.out.println("Unknown choice");
        }
    }

    private void requestPayment(String sessionToken) throws IOException {
        String orderId = terminal.ask("Unpaid confirmed order ID");
        PaymentService.PaymentView attempt = payments.requestPayment(sessionToken, orderId);
        System.out.println("Gateway reference: " + attempt.gatewayReference()
                + " | amount: " + attempt.amount());
        if (sandboxGateway.isEmpty()) {
            return;
        }
        SimulatedPaymentGateway simulator = sandboxGateway.get();
        System.out.println("Sandbox only: 1 Gateway approves | 2 Gateway declines | 3 Wait");
        switch (terminal.ask("Gateway simulation")) {
            case "1" -> simulator.simulateSettlement(attempt.gatewayReference(), true);
            case "2" -> simulator.simulateSettlement(
                    attempt.gatewayReference(), false);
            case "3" -> {
                System.out.println("Payment still pending");
                return;
            }
            default -> {
                System.out.println("No simulated confirmation");
                return;
            }
        }
        System.out.println("Verified outcome: "
                + payments.verifyGatewayResult(attempt.gatewayReference()).status());
    }

    void paymentHistory(String sessionToken) throws IOException {
        String orderId = terminal.ask("Your order ID");
        var attempts = payments.paymentHistory(sessionToken, orderId);
        if (attempts.isEmpty()) {
            System.out.println("No payment attempts have been recorded for this order");
        }
        attempts.forEach(attempt -> System.out.println(attempt.gatewayReference()
                + " | amount=" + attempt.amount() + " | status=" + attempt.status()));
    }
}
