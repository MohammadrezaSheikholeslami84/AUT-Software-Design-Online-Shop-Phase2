package ir.ac.aut.onlineshop;

import ir.ac.aut.onlineshop.bootstrap.StoreApplication;
import ir.ac.aut.onlineshop.controller.ConsoleApp;
import ir.ac.aut.onlineshop.model.Money;
import ir.ac.aut.onlineshop.model.ProductDraft;
import java.util.List;

/** Main entry point; only constructs dependencies and demo seed data. */
public final class Main {
    private Main() {
    }

    public static void main(String[] args) {
        StoreApplication app = new StoreApplication();
        String administratorSession = app.accounts().login("admin@demo.local", "AdminPass123");
        String electronics = app.catalog().createCategory(administratorSession, "Electronics");
        String books = app.catalog().createCategory(administratorSession, "Books");
        app.catalog().createProduct(administratorSession, new ProductDraft("Laptop", "Study laptop",
                Money.of("1500.00"), "Demo", electronics, List.of(), 10));
        app.catalog().createProduct(administratorSession,
                new ProductDraft("Algorithms Book", "Study resource",
                Money.of("49.50"), "Demo", books, List.of(), 25));
        app.accounts().logout(administratorSession);
        System.out.println("DEMO ADMIN LOGIN: admin@demo.local / AdminPass123");
        new ConsoleApp(app).run();
    }
}
