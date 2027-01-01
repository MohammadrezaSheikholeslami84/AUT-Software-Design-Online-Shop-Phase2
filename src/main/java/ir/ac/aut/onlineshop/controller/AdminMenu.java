package ir.ac.aut.onlineshop.controller;

import java.io.IOException;

/** Administrator navigation; each action is handled by the controller that owns it. */
final class AdminMenu {
    private final CatalogController catalog;
    private final InventoryController inventory;
    private final OrderController orders;
    private final AccountController account;
    private final Terminal terminal;

    AdminMenu(CatalogController catalog, InventoryController inventory, OrderController orders,
              AccountController account, Terminal terminal) {
        this.catalog = catalog;
        this.inventory = inventory;
        this.orders = orders;
        this.account = account;
        this.terminal = terminal;
    }

    void show(String sessionToken) throws IOException {
        System.out.println("\nADMIN: 1 Create category | 2 Categories | 3 Create product | "
                + "4 Edit product | 5 Deactivate product | 6 Inventory | 7 Orders | "
                + "8 All products | 9 Logout");
        switch (terminal.ask("Choice")) {
            case "1" -> catalog.createCategory(sessionToken);
            case "2" -> catalog.printCategories();
            case "3" -> catalog.createProduct(sessionToken);
            case "4" -> catalog.editProduct(sessionToken);
            case "5" -> catalog.deactivateProduct(sessionToken);
            case "6" -> inventory.show(sessionToken);
            case "7" -> orders.administratorOrders(sessionToken);
            case "8" -> catalog.showAllForAdministrator(sessionToken);
            case "9" -> account.logout();
            default -> System.out.println("Unknown choice");
        }
    }
}
