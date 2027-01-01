package ir.ac.aut.onlineshop.controller;

import ir.ac.aut.onlineshop.model.Address;
import ir.ac.aut.onlineshop.model.OrderStatus;
import ir.ac.aut.onlineshop.service.AccountService;
import ir.ac.aut.onlineshop.service.OrderService;
import java.io.IOException;
import java.util.List;
import java.util.Locale;

/** US20-US22, US26-US27 and US36: checkout, order history and order administration. */
final class OrderController {
    private final AccountService accounts;
    private final OrderService orders;
    private final CartController cart;
    private final Terminal terminal;

    OrderController(AccountService accounts, OrderService orders, CartController cart,
                    Terminal terminal) {
        this.accounts = accounts;
        this.orders = orders;
        this.cart = cart;
        this.terminal = terminal;
    }

    void checkout(String sessionToken) throws IOException {
        cart.printCart(sessionToken);
        List<Address> addresses = accounts.addresses(sessionToken);
        if (addresses.isEmpty()) {
            System.out.println("Add a delivery address before checkout");
            return;
        }
        addresses.forEach(address -> System.out.println(
                address.id() + " | " + address.details().label()));
        String draftId = orders.beginCheckout(sessionToken);
        orders.selectShippingAddress(sessionToken, draftId, terminal.ask("Address ID"));
        OrderService.OrderView preview = orders.myOrder(sessionToken, draftId);
        System.out.println("Order draft: " + preview.id()
                + " | Final payable amount: " + preview.amount());
        if (terminal.yesNo("Confirm checkout and reserve stock?")) {
            System.out.println("Confirmed: " + orders.confirmCheckout(sessionToken, draftId));
        } else {
            orders.cancelMyOrder(sessionToken, draftId);
            System.out.println("Checkout cancelled; cart unchanged");
        }
    }

    void myOrders(String sessionToken) throws IOException {
        orders.myOrders(sessionToken).forEach(this::printOrderSummary);
        if (terminal.yesNo("Show one order's details?")) {
            System.out.println(orders.myOrder(sessionToken, terminal.ask("Order ID")));
        }
    }

    void administratorOrders(String sessionToken) throws IOException {
        String filterInput = terminal.optional(
                "Filter status (DRAFT/PENDING_PAYMENT/PAID/CANCELLED), blank=all");
        OrderStatus filter = filterInput == null
                ? null : OrderStatus.valueOf(filterInput.toUpperCase(Locale.ROOT));
        orders.allOrders(sessionToken, filter).forEach(this::printOrderSummary);
        if (terminal.yesNo("Show order details?")) {
            System.out.println(orders.administrativeOrder(sessionToken, terminal.ask("Order ID")));
        }
        if (terminal.yesNo("Cancel an unpaid order and release its stock?")) {
            System.out.println("Cancelled: " + orders
                    .cancelOrderAsAdministrator(sessionToken, terminal.ask("Order ID")));
        }
    }

    private void printOrderSummary(OrderService.OrderView order) {
        System.out.println(order.id() + " | " + order.status() + " | " + order.amount());
    }

    void cancel(String sessionToken) throws IOException {
        System.out.println("Cancelled: "
                + orders.cancelMyOrder(sessionToken, terminal.ask("Unpaid order ID")));
    }
}
