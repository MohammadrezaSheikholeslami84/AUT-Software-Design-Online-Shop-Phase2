package ir.ac.aut.onlineshop.controller;

import java.io.IOException;

/** Navigation for signed-in customers; each action is handled by its controller. */
final class CustomerMenu {
    private final AccountController account;
    private final CatalogController catalog;
    private final CartController cart;
    private final OrderController orders;
    private final PaymentController payments;
    private final Terminal terminal;

    CustomerMenu(AccountController account, CatalogController catalog, CartController cart,
                 OrderController orders, PaymentController payments, Terminal terminal) {
        this.account = account;
        this.catalog = catalog;
        this.cart = cart;
        this.orders = orders;
        this.payments = payments;
        this.terminal = terminal;
    }

    void show(String sessionToken) throws IOException {
        System.out.println("\nCUSTOMER: 1 Profile | 2 Edit profile | 3 Addresses | "
                + "4 Cart | 5 Checkout | "
                + "6 Payment | 7 My orders | 8 Review | 9 Rating | 10 Products | "
                + "11 Search/filter | 12 Product details/reviews | 13 Logout | "
                + "14 Categories | 15 Category products | 16 Payment history | "
                + "17 Cancel unpaid order | 18 New recovery code");
        switch (terminal.ask("Choice")) {
            case "1" -> account.showProfile();
            case "2" -> account.updateProfile();
            case "3" -> account.addressMenu();
            case "4" -> cart.show(sessionToken);
            case "5" -> orders.checkout(sessionToken);
            case "6" -> payments.show(sessionToken);
            case "7" -> orders.myOrders(sessionToken);
            case "8" -> catalog.submitReview(sessionToken);
            case "9" -> catalog.submitRating(sessionToken);
            case "10" -> catalog.browse();
            case "11" -> catalog.catalogFilters();
            case "12" -> catalog.showProductDetails();
            case "13" -> account.logout();
            case "14" -> catalog.printCategories();
            case "15" -> catalog.showProductsInCategory();
            case "16" -> payments.paymentHistory(sessionToken);
            case "17" -> orders.cancel(sessionToken);
            case "18" -> account.issueRecoveryCode();
            default -> System.out.println("Unknown choice");
        }
    }
}
