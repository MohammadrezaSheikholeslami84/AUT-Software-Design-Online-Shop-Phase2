package ir.ac.aut.onlineshop.cli;

import ir.ac.aut.onlineshop.model.Address;
import ir.ac.aut.onlineshop.model.AddressDetails;
import ir.ac.aut.onlineshop.model.DomainException;
import ir.ac.aut.onlineshop.model.Money;
import ir.ac.aut.onlineshop.model.OrderStatus;
import ir.ac.aut.onlineshop.model.ProductDraft;
import ir.ac.aut.onlineshop.model.ProductFilter;
import ir.ac.aut.onlineshop.model.ProductUpdate;
import ir.ac.aut.onlineshop.model.Role;
import ir.ac.aut.onlineshop.model.SortOption;
import ir.ac.aut.onlineshop.service.AccountService;
import ir.ac.aut.onlineshop.service.CartService;
import ir.ac.aut.onlineshop.service.CatalogService;
import ir.ac.aut.onlineshop.service.OrderService;
import ir.ac.aut.onlineshop.service.PaymentService;
import ir.ac.aut.onlineshop.service.StoreApplication;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;

/** Presentation-only CLI: delegates domain rules and authorization to services. */
public final class ConsoleApp {
    private final StoreApplication app;
    private final BufferedReader reader;
    private String sessionToken;

    public ConsoleApp(StoreApplication app) {
        this.app = app;
        reader = new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8));
    }

    public void run() {
        System.out.println("Online Store | AUT Software Design | In-memory demonstration");
        boolean running = true;
        while (running) {
            try {
                if (sessionToken == null) {
                    running = guestMenu();
                } else if (app.accounts().viewProfile(sessionToken).role() == Role.ADMINISTRATOR) {
                    administratorMenu();
                } else {
                    customerMenu();
                }
            } catch (DomainException | IllegalArgumentException | IllegalStateException exception) {
                System.out.println("Error: " + exception.getMessage());
            } catch (IOException exception) {
                System.err.println("Cannot read terminal: " + exception.getMessage());
                running = false;
            }
        }
    }

    private boolean guestMenu() throws IOException {
        System.out.println("\nGUEST: 1 Register | 2 Login | 3 Recover password | "
                + "4 Products | 5 Search | 6 Filter/sort | 7 Categories | "
                + "8 Product details | 9 Category products | 0 Exit");
        switch (ask("Choice")) {
            case "1" -> register();
            case "2" -> login();
            case "3" -> recoverPassword();
            case "4" -> printProducts(app.catalog().browse());
            case "5" -> printProducts(app.catalog().search(ask("Search text (up to 100 chars)")));
            case "6" -> catalogFilters();
            case "7" -> printCategories();
            case "8" -> showProductDetails();
            case "9" -> showProductsInCategory();
            case "0" -> {
                return false;
            }
            default -> System.out.println("Unknown choice");
        }
        return true;
    }

    private void customerMenu() throws IOException {
        System.out.println("\nCUSTOMER: 1 Profile | 2 Edit profile | 3 Addresses | "
                + "4 Cart | 5 Checkout | "
                + "6 Payment | 7 My orders | 8 Review | 9 Rating | 10 Products | "
                + "11 Search/filter | 12 Product details/reviews | 13 Logout | "
                + "14 Categories | 15 Category products | 16 Payment history | "
                + "17 Cancel unpaid order | 18 New recovery code");
        switch (ask("Choice")) {
            case "1" -> System.out.println(app.accounts().viewProfile(sessionToken));
            case "2" -> updateProfile();
            case "3" -> addressMenu();
            case "4" -> cartMenu();
            case "5" -> checkout();
            case "6" -> payment();
            case "7" -> myOrders();
            case "8" -> submitReview();
            case "9" -> submitRating();
            case "10" -> printProducts(app.catalog().browse());
            case "11" -> catalogFilters();
            case "12" -> showProductDetails();
            case "13" -> logout();
            case "14" -> printCategories();
            case "15" -> showProductsInCategory();
            case "16" -> paymentHistory();
            case "17" -> System.out.println("Cancelled: "
                    + app.orders().cancelMyOrder(sessionToken, ask("Unpaid order ID")));
            case "18" -> System.out.println("Save this NEW single-use recovery code privately: "
                    + app.accounts().issueRecoveryCode(sessionToken));
            default -> System.out.println("Unknown choice");
        }
    }

    private void administratorMenu() throws IOException {
        System.out.println("\nADMIN: 1 Create category | 2 Categories | 3 Create product | "
                + "4 Edit product | 5 Deactivate product | 6 Inventory | 7 Orders | "
                + "8 All products | 9 Logout");
        switch (ask("Choice")) {
            case "1" -> System.out.println("Category ID: "
                    + app.catalog().createCategory(sessionToken, ask("Category name")));
            case "2" -> printCategories();
            case "3" -> createProduct();
            case "4" -> editProduct();
            case "5" -> {
                app.catalog().deactivateProduct(sessionToken, ask("Product ID"));
                System.out.println("Product is now inactive");
            }
            case "6" -> inventoryMenu();
            case "7" -> administratorOrders();
            case "8" -> printProducts(app.catalog().allForAdministrator(sessionToken));
            case "9" -> logout();
            default -> System.out.println("Unknown choice");
        }
    }

    private void register() throws IOException {
        String name = ask("Full name");
        String email = optional("Email (optional)");
        String phone = optional("Mobile phone (optional)");
        String password = ask("Password (>=8 chars)");
        String id = app.accounts().register(name, email, phone, password);
        String enrollmentSession = app.accounts().login(email == null ? phone : email, password);
        try {
            System.out.println("Registered user: " + id);
            System.out.println("SAVE this single-use recovery code in a private location: "
                    + app.accounts().issueRecoveryCode(enrollmentSession));
        } finally {
            app.accounts().logout(enrollmentSession);
        }
    }

    private void login() throws IOException {
        sessionToken = app.accounts().login(ask("Email or mobile"), ask("Password"));
        System.out.println("Logged in successfully");
    }

    private void logout() {
        app.accounts().logout(sessionToken);
        sessionToken = null;
        System.out.println("Logged out");
    }

    private void recoverPassword() throws IOException {
        String contact = ask("Registered email or mobile");
        String backupCode = ask("Previously saved recovery code");
        String authorization = app.accounts().startRecovery(contact, backupCode);
        app.accounts().completeRecovery(authorization, ask("New password"));
        System.out.println("Password changed; sessions revoked and recovery code consumed");
        System.out.println("Log in to generate a new recovery code (customer menu: 18)");
    }

    private void updateProfile() throws IOException {
        AccountService.Profile old = app.accounts().viewProfile(sessionToken);
        String name = defaulted("Name", old.fullName());
        String email = defaulted("Email", old.email());
        String phone = defaulted("Phone", old.phone());
        app.accounts().updateProfile(sessionToken, name, email, phone);
        System.out.println("Profile saved");
    }

    private void addressMenu() throws IOException {
        System.out.println("Addresses: 1 List | 2 Add | 3 Edit | 4 Remove | 5 Set default");
        switch (ask("Choice")) {
            case "1" -> app.accounts().addresses(sessionToken).forEach(address ->
                    System.out.println(address.id() + " | " + address.details()
                            + (address.isDefaultAddress() ? " [default]" : "")));
            case "2" -> System.out.println("Address ID: " + app.accounts().addAddress(
                    sessionToken, readAddress(), yesNo("Make default?")));
            case "3" -> app.accounts().updateAddress(
                    sessionToken, ask("Address ID"), readAddress());
            case "4" -> app.accounts().removeAddress(sessionToken, ask("Address ID"));
            case "5" -> app.accounts().setDefaultAddress(sessionToken, ask("Address ID"));
            default -> System.out.println("Unknown choice");
        }
    }

    private AddressDetails readAddress() throws IOException {
        return new AddressDetails(ask("Recipient"), ask("Phone"), ask("Country"),
                ask("City"), ask("Street"), ask("Postal code"), ask("Label"));
    }

    private void cartMenu() throws IOException {
        System.out.println("Cart: 1 View | 2 Add | 3 Change quantity | 4 Remove | 5 Clear");
        switch (ask("Choice")) {
            case "1" -> printCart();
            case "2" -> app.carts().addProduct(sessionToken, ask("Product ID"), number("Quantity"));
            case "3" -> app.carts().changeQuantity(
                    sessionToken, ask("Product ID"), number("New quantity"));
            case "4" -> app.carts().removeProduct(sessionToken, ask("Product ID"));
            case "5" -> app.carts().clear(sessionToken);
            default -> System.out.println("Unknown choice");
        }
    }

    private void printCart() {
        CartService.CartView cart = app.carts().view(sessionToken);
        cart.items().forEach(item -> System.out.println(item.productName() + " x "
                + item.quantity() + " @ " + item.unitPrice() + " = " + item.lineTotal()));
        System.out.println("Total: " + cart.total());
    }

    private void checkout() throws IOException {
        printCart();
        List<Address> addresses = app.accounts().addresses(sessionToken);
        if (addresses.isEmpty()) {
            System.out.println("Add a delivery address before checkout");
            return;
        }
        addresses.forEach(address -> System.out.println(
                address.id() + " | " + address.details().label()));
        String draftId = app.orders().beginCheckout(sessionToken);
        app.orders().selectShippingAddress(sessionToken, draftId, ask("Address ID"));
        OrderService.OrderView preview = app.orders().myOrder(sessionToken, draftId);
        System.out.println("Order draft: " + preview.id()
                + " | Final payable amount: " + preview.amount());
        if (yesNo("Confirm checkout and reserve stock?")) {
            System.out.println("Confirmed: " + app.orders().confirmCheckout(sessionToken, draftId));
        } else {
            app.orders().cancelMyOrder(sessionToken, draftId);
            System.out.println("Checkout cancelled; cart unchanged");
        }
    }

    private void payment() throws IOException {
        System.out.println("Payment: 1 Request/simulate | 2 Refresh existing gateway result");
        switch (ask("Choice")) {
            case "1" -> requestPayment();
            case "2" -> {
                String orderId = ask("Your order ID");
                String reference = ask("Existing gateway reference");
                System.out.println("Verified outcome: " + app.payments()
                        .refreshMyPayment(sessionToken, orderId, reference).status());
            }
            default -> System.out.println("Unknown choice");
        }
    }

    private void requestPayment() throws IOException {
        String orderId = ask("Unpaid confirmed order ID");
        PaymentService.PaymentView attempt = app.payments().requestPayment(sessionToken, orderId);
        System.out.println("Gateway reference: " + attempt.gatewayReference()
                + " | amount: " + attempt.amount());
        System.out.println("Sandbox only: 1 Gateway approves | 2 Gateway declines | 3 Wait");
        switch (ask("Gateway simulation")) {
            case "1" -> app.simulatedGateway().simulateSettlement(attempt.gatewayReference(), true);
            case "2" -> app.simulatedGateway().simulateSettlement(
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
                + app.payments().verifyGatewayResult(attempt.gatewayReference()).status());
    }

    private void myOrders() throws IOException {
        app.orders().myOrders(sessionToken).forEach(this::printOrderSummary);
        if (yesNo("Show one order's details?")) {
            System.out.println(app.orders().myOrder(sessionToken, ask("Order ID")));
        }
    }

    private void submitReview() throws IOException {
        String id = app.reviews().submitReview(sessionToken, ask("Product ID"), ask("Review text"));
        System.out.println("Review created: " + id);
    }

    private void submitRating() throws IOException {
        app.reviews().rateProduct(sessionToken, ask("Product ID"), number("Score (1..5)"));
        System.out.println("Rating saved");
    }

    private void paymentHistory() throws IOException {
        String orderId = ask("Your order ID");
        var attempts = app.payments().paymentHistory(sessionToken, orderId);
        if (attempts.isEmpty()) {
            System.out.println("No payment attempts have been recorded for this order");
        }
        attempts.forEach(attempt -> System.out.println(attempt.gatewayReference()
                + " | amount=" + attempt.amount() + " | status=" + attempt.status()));
    }

    private void showProductsInCategory() throws IOException {
        printCategories();
        printProducts(app.catalog().productsInCategory(ask("Category ID")));
    }

    private void printCategories() {
        app.catalog().activeCategories().forEach(c ->
                System.out.println(c.id() + " | " + c.name()));
    }

    private void printProducts(List<CatalogService.ProductView> products) {
        if (products.isEmpty()) {
            System.out.println("No matching products found");
        }
        products.forEach(p -> System.out.println(p.id() + " | " + p.name() + " | "
                + p.price() + " | stock=" + p.stock() + " | rating="
                + String.format("%.2f", p.averageRating()) + " | active=" + p.active()));
    }

    private void showProductDetails() throws IOException {
        String productId = ask("Product ID");
        System.out.println(app.catalog().productDetails(productId));
        app.reviews().reviewsForProduct(productId).forEach(System.out::println);
    }

    private void catalogFilters() throws IOException {
        System.out.println("1 Search | 2 Filter | 3 Sort all");
        switch (ask("Choice")) {
            case "1" -> printProducts(app.catalog().search(ask("Search text")));
            case "2" -> {
                ProductFilter filter = new ProductFilter(optional("Category ID"),
                        optionalMoney("Minimum price"), optionalMoney("Maximum price"),
                        optional("Brand"), optionalInt("Minimum score (1..5)"),
                        yesNo("Stock only?"));
                printProducts(app.catalog().filter(filter));
            }
            case "3" -> {
                System.out.println("Sort options: " + Arrays.toString(SortOption.values()));
                SortOption option = SortOption.valueOf(ask("Sort option").toUpperCase());
                printProducts(app.catalog().sort(app.catalog().browse(), option));
            }
            default -> System.out.println("Unknown choice");
        }
    }

    private void createProduct() throws IOException {
        printCategories();
        ProductDraft draft = new ProductDraft(ask("Name"), ask("Description"),
                money("Price"), ask("Brand"), ask("Category ID"),
                images("Comma-separated image URLs (optional)"), number("Initial stock"));
        String id = app.catalog().createProduct(sessionToken, draft);
        System.out.println("Product created: " + id);
    }

    private void editProduct() throws IOException {
        String id = ask("Existing product ID");
        var previous = app.catalog().administrativeDetails(sessionToken, id);
        ProductUpdate update = new ProductUpdate(defaulted("Name", previous.name()),
                defaulted("Description", previous.description()),
                new Money(new BigDecimal(defaulted("Price", previous.price().toString()))),
                defaulted("Brand", previous.brand()),
                defaulted("Category ID", previous.category().id()),
                images("New image URLs (blank = none)"));
        app.catalog().editProduct(sessionToken, id, update);
        System.out.println("Product updated (inventory is managed separately)");
    }

    private void inventoryMenu() throws IOException {
        System.out.println("Inventory: 1 List | 2 Adjust | 3 Audit history");
        switch (ask("Choice")) {
            case "1" -> app.inventory().viewInventory(sessionToken)
                    .forEach((id, count) -> System.out.println(id + ": " + count));
            case "2" -> app.inventory().adjustStock(sessionToken,
                    ask("Product ID"), number("Signed change (+/-)"));
            case "3" -> app.inventory().stockHistory(sessionToken, ask("Product ID"))
                    .forEach(System.out::println);
            default -> System.out.println("Unknown choice");
        }
    }

    private void administratorOrders() throws IOException {
        String filterInput = optional(
                "Filter status (DRAFT/PENDING_PAYMENT/PAID/CANCELLED), blank=all");
        OrderStatus filter = filterInput == null
                ? null : OrderStatus.valueOf(filterInput.toUpperCase());
        app.orders().allOrders(sessionToken, filter).forEach(this::printOrderSummary);
        if (yesNo("Show order details?")) {
            System.out.println(app.orders().administrativeOrder(sessionToken, ask("Order ID")));
        }
        if (yesNo("Cancel an unpaid order and release its stock?")) {
            System.out.println("Cancelled: " + app.orders()
                    .cancelOrderAsAdministrator(sessionToken, ask("Order ID")));
        }
    }

    private void printOrderSummary(OrderService.OrderView order) {
        System.out.println(order.id() + " | " + order.status() + " | " + order.amount());
    }

    private String ask(String prompt) throws IOException {
        System.out.print(prompt + ": ");
        String value = reader.readLine();
        if (value == null) {
            throw new IOException("End of terminal input");
        }
        return value.trim();
    }

    private String optional(String prompt) throws IOException {
        String value = ask(prompt);
        return value.isBlank() ? null : value;
    }

    private String defaulted(String prompt, String previous) throws IOException {
        String value = ask(prompt + " [" + previous + "]");
        return value.isBlank() ? previous : value;
    }

    private int number(String prompt) throws IOException {
        return Integer.parseInt(ask(prompt));
    }

    private Integer optionalInt(String prompt) throws IOException {
        String value = optional(prompt);
        return value == null ? null : Integer.valueOf(value);
    }

    private Money money(String prompt) throws IOException {
        return Money.of(ask(prompt));
    }

    private Money optionalMoney(String prompt) throws IOException {
        String value = optional(prompt);
        return value == null ? null : Money.of(value);
    }

    private boolean yesNo(String prompt) throws IOException {
        return ask(prompt + " (y/n)").equalsIgnoreCase("y");
    }

    private List<String> images(String prompt) throws IOException {
        String raw = optional(prompt);
        return raw == null ? List.of() : Arrays.stream(raw.split(","))
                .map(String::trim).filter(s -> !s.isBlank()).toList();
    }
}
