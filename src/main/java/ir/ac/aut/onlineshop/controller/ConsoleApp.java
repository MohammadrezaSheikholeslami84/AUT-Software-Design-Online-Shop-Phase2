package ir.ac.aut.onlineshop.controller;

import ir.ac.aut.onlineshop.bootstrap.StoreApplication;
import ir.ac.aut.onlineshop.model.DomainException;
import ir.ac.aut.onlineshop.model.Role;
import java.io.IOException;

/** Wires the terminal menus and dispatches according to the current session. */
public final class ConsoleApp {
    private final AccountController account;
    private final GuestMenu guest;
    private final CustomerMenu customer;
    private final AdminMenu admin;

    public ConsoleApp(StoreApplication app) {
        Terminal terminal = new Terminal();
        account = new AccountController(app.accounts(), terminal);
        CatalogController catalog = new CatalogController(app.catalog(), app.reviews(), terminal);
        CartController cart = new CartController(app.carts(), terminal);
        OrderController orders = new OrderController(app.accounts(), app.orders(), cart, terminal);
        PaymentController payments = new PaymentController(app.payments(), app.sandboxGateway(), terminal);
        guest = new GuestMenu(account, catalog, terminal);
        customer = new CustomerMenu(account, catalog, cart, orders, payments, terminal);
        admin = new AdminMenu(app.catalog(), app.inventory(), catalog, orders, account, terminal);
    }

    public void run() {
        System.out.println("Online Store | AUT Software Design | In-memory demonstration");
        boolean running = true;
        while (running) {
            try {
                String sessionToken = account.sessionToken();
                if (sessionToken == null) {
                    running = guest.show();
                } else if (account.role() == Role.ADMINISTRATOR) {
                    admin.show(sessionToken);
                } else {
                    customer.show(sessionToken);
                }
            } catch (DomainException | IllegalArgumentException | IllegalStateException exception) {
                System.out.println("Error: " + exception.getMessage());
            } catch (IOException exception) {
                System.err.println("Cannot read terminal: " + exception.getMessage());
                running = false;
            }
        }
    }
}
