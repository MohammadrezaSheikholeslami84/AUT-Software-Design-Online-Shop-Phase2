package ir.ac.aut.onlineshop.controller;

import ir.ac.aut.onlineshop.model.ProductFilter;
import ir.ac.aut.onlineshop.model.SortOption;
import ir.ac.aut.onlineshop.service.CatalogService;
import ir.ac.aut.onlineshop.service.ReviewService;
import java.io.IOException;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/** US08-US14 and US30-US35: browsing, reviews and the administrator's catalog actions. */
final class CatalogController {
    private final CatalogService catalog;
    private final ReviewService reviews;
    private final Terminal terminal;

    CatalogController(CatalogService catalog, ReviewService reviews, Terminal terminal) {
        this.catalog = catalog;
        this.reviews = reviews;
        this.terminal = terminal;
    }

    void showProductsInCategory() throws IOException {
        printCategories();
        printProducts(catalog.productsInCategory(terminal.ask("Category ID")));
    }

    void printCategories() {
        catalog.activeCategories().forEach(c ->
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

    void showProductDetails() throws IOException {
        String productId = terminal.ask("Product ID");
        System.out.println(catalog.productDetails(productId));
        reviews.reviewsForProduct(productId).forEach(System.out::println);
    }

    void catalogFilters() throws IOException {
        System.out.println("1 Search | 2 Filter | 3 Sort all");
        switch (terminal.ask("Choice")) {
            case "1" -> printProducts(catalog.search(terminal.ask("Search text")));
            case "2" -> {
                ProductFilter filter = new ProductFilter(terminal.optional("Category ID"),
                        terminal.optionalMoney("Minimum price"), terminal.optionalMoney("Maximum price"),
                        terminal.optional("Brand"), terminal.optionalInt("Minimum score (1..5)"),
                        terminal.yesNo("Stock only?"));
                printProducts(catalog.filter(filter));
            }
            case "3" -> {
                System.out.println("Sort options: " + Arrays.toString(SortOption.values()));
                SortOption option = SortOption.valueOf(terminal.ask("Sort option").toUpperCase(Locale.ROOT));
                printProducts(catalog.sort(catalog.browse(), option));
            }
            default -> System.out.println("Unknown choice");
        }
    }

    void submitReview(String sessionToken) throws IOException {
        String id = reviews.submitReview(sessionToken, terminal.ask("Product ID"), terminal.ask("Review text"));
        System.out.println("Review created: " + id);
    }

    void submitRating(String sessionToken) throws IOException {
        reviews.rateProduct(sessionToken, terminal.ask("Product ID"), terminal.number("Score (1..5)"));
        System.out.println("Rating saved");
    }

    void browse() {
        printProducts(catalog.browse());
    }

    void search() throws IOException {
        printProducts(catalog.search(terminal.ask("Search text (up to 100 chars)")));
    }

    void showAllForAdministrator(String sessionToken) {
        printProducts(catalog.allForAdministrator(sessionToken));
    }
}
