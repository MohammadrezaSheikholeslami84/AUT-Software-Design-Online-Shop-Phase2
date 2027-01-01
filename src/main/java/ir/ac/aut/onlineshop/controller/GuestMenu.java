package ir.ac.aut.onlineshop.controller;

import java.io.IOException;

/** Navigation for visitors who are not signed in. */
final class GuestMenu {
    private final AccountController account;
    private final CatalogController catalog;
    private final Terminal terminal;

    GuestMenu(AccountController account, CatalogController catalog, Terminal terminal) {
        this.account = account;
        this.catalog = catalog;
        this.terminal = terminal;
    }

    boolean show() throws IOException {
        System.out.println("\nGUEST: 1 Register | 2 Login | 3 Recover password | "
                + "4 Products | 5 Search | 6 Filter/sort | 7 Categories | "
                + "8 Product details | 9 Category products | 0 Exit");
        switch (terminal.ask("Choice")) {
            case "1" -> account.register();
            case "2" -> account.login();
            case "3" -> account.recoverPassword();
            case "4" -> catalog.browse();
            case "5" -> catalog.search();
            case "6" -> catalog.catalogFilters();
            case "7" -> catalog.printCategories();
            case "8" -> catalog.showProductDetails();
            case "9" -> catalog.showProductsInCategory();
            case "0" -> {
                return false;
            }
            default -> System.out.println("Unknown choice");
        }
        return true;
    }
}
