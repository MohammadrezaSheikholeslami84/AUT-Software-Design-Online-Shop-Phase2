package ir.ac.aut.onlineshop.controller;

import ir.ac.aut.onlineshop.model.Money;
import ir.ac.aut.onlineshop.model.ProductDraft;
import ir.ac.aut.onlineshop.model.ProductUpdate;
import ir.ac.aut.onlineshop.service.CatalogService;
import ir.ac.aut.onlineshop.service.InventoryService;
import java.io.IOException;
import java.math.BigDecimal;
import java.util.List;

final class AdminMenu {
    private final CatalogService catalog;
    private final InventoryService inventory;
    private final CatalogController catalogMenu;
    private final OrderController orders;
    private final AccountController account;
    private final Terminal terminal;

    AdminMenu(CatalogService catalog, InventoryService inventory, CatalogController catalogMenu, OrderController orders, AccountController account,
              Terminal terminal) {
        this.catalog = catalog;
        this.inventory = inventory;
        this.catalogMenu = catalogMenu;
        this.orders = orders;
        this.account = account;
        this.terminal = terminal;
    }

    void show(String sessionToken) throws IOException {
        System.out.println("\nADMIN: 1 Create category | 2 Categories | 3 Create product | "
                + "4 Edit product | 5 Deactivate product | 6 Inventory | 7 Orders | "
                + "8 All products | 9 Logout");
        switch (terminal.ask("Choice")) {
            case "1" -> System.out.println("Category ID: "
                    + catalog.createCategory(sessionToken, terminal.ask("Category name")));
            case "2" -> catalogMenu.printCategories();
            case "3" -> createProduct(sessionToken);
            case "4" -> editProduct(sessionToken);
            case "5" -> {
                catalog.deactivateProduct(sessionToken, terminal.ask("Product ID"));
                System.out.println("Product is now inactive");
            }
            case "6" -> inventoryMenu(sessionToken);
            case "7" -> orders.administratorOrders(sessionToken);
            case "8" -> catalogMenu.showAllForAdministrator(sessionToken);
            case "9" -> account.logout();
            default -> System.out.println("Unknown choice");
        }
    }

    private void createProduct(String sessionToken) throws IOException {
        catalogMenu.printCategories();
        ProductDraft draft = new ProductDraft(terminal.ask("Name"), terminal.ask("Description"),
                terminal.money("Price"), terminal.ask("Brand"), terminal.ask("Category ID"),
                terminal.images("Comma-separated image URLs (optional)"), terminal.number("Initial stock"));
        String id = catalog.createProduct(sessionToken, draft);
        System.out.println("Product created: " + id);
    }

    private void editProduct(String sessionToken) throws IOException {
        String id = terminal.ask("Existing product ID");
        var previous = catalog.administrativeDetails(sessionToken, id);
        ProductUpdate update = new ProductUpdate(terminal.defaulted("Name", previous.name()),
                terminal.defaulted("Description", previous.description()),
                new Money(new BigDecimal(terminal.defaulted("Price", previous.price().toString()))),
                terminal.defaulted("Brand", previous.brand()),
                terminal.defaulted("Category ID", previous.category().id()),
                terminal.images("New image URLs (blank = none)"));
        catalog.editProduct(sessionToken, id, update);
        System.out.println("Product updated (inventory is managed separately)");
    }

    private void inventoryMenu(String sessionToken) throws IOException {
        System.out.println("Inventory: 1 List | 2 Adjust | 3 Audit history");
        switch (terminal.ask("Choice")) {
            case "1" -> inventory.viewInventory(sessionToken)
                    .forEach((id, count) -> System.out.println(id + ": " + count));
            case "2" -> inventory.adjustStock(sessionToken,
                    terminal.ask("Product ID"), terminal.number("Signed change (+/-)"));
            case "3" -> inventory.stockHistory(sessionToken, terminal.ask("Product ID"))
                    .forEach(System.out::println);
            default -> System.out.println("Unknown choice");
        }
    }
}
