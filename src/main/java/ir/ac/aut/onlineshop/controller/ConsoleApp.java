package ir.ac.aut.onlineshop.controller;

import ir.ac.aut.onlineshop.model.DomainException;
import ir.ac.aut.onlineshop.model.Role;
import ir.ac.aut.onlineshop.service.AccountService;
import ir.ac.aut.onlineshop.service.CartService;
import ir.ac.aut.onlineshop.service.CatalogService;
import ir.ac.aut.onlineshop.service.InventoryService;
import ir.ac.aut.onlineshop.service.OrderService;
import ir.ac.aut.onlineshop.service.PaymentService;
import ir.ac.aut.onlineshop.service.ReviewService;
import ir.ac.aut.onlineshop.service.SimulatedPaymentGateway;
import java.io.IOException;
import java.util.Optional;

/**
 * Console front controller: builds the controllers from the services it is given and
 * dispatches each turn to the menu for the current session's role.
 */
public final class ConsoleApp {
    private final AccountController account;
    private final GuestMenu guest;
    private final CustomerMenu customer;
    private final AdminMenu admin;

    public ConsoleApp(AccountService accounts, CatalogService catalogService, CartService carts,
                      InventoryService inventoryService, OrderService orderService,
                      PaymentService paymentService, ReviewService reviews,
                      Optional<SimulatedPaymentGateway> sandboxGateway) {
        Terminal terminal = new Terminal();
        account = new AccountController(accounts, terminal);
        CatalogController catalog = new CatalogController(catalogService, reviews, terminal);
        CartController cart = new CartController(carts, terminal);
        OrderController orders = new OrderController(accounts, orderService, cart, terminal);
        PaymentController payments = new PaymentController(paymentService, sandboxGateway, terminal);
        InventoryController inventory = new InventoryController(inventoryService, terminal);
        guest = new GuestMenu(account, catalog, terminal);
        customer = new CustomerMenu(account, catalog, cart, orders, payments, terminal);
        admin = new AdminMenu(catalog, inventory, orders, account, terminal);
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
            } catch (RuntimeException failure) {
                // For example a repository that could not read or write its data. The
                // operation did not complete, so nothing is reported as found or saved.
                System.out.println("Error: the operation could not be completed: "
                        + failure.getMessage());
            }
        }
    }
}
