package ir.ac.aut.onlineshop;

import ir.ac.aut.onlineshop.bootstrap.StoreApplication;
import ir.ac.aut.onlineshop.model.Money;
import ir.ac.aut.onlineshop.model.ProductDraft;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

/**
 * Console checks for the controller layer: input FORM is rejected before any service is
 * called, and rules moved into services are still reported to the user.
 */
public final class ControllerLayerTests {
    private static int checks;
    private static int scenarios;

    private ControllerLayerTests() {
    }

    public static void main(String[] args) {
        run("malformed numbers are rejected by the controller", ControllerLayerTests::wholeNumbers);
        run("malformed amounts are rejected by the controller", ControllerLayerTests::amounts);
        run("checkout address rule now comes from OrderService",
                ControllerLayerTests::checkoutWithoutAddress);
        run("registration leaves no signed-in session", ControllerLayerTests::registration);
        System.out.println("PASS: " + scenarios + " controller scenarios; " + checks + " checks");
    }

    private static void wholeNumbers() {
        Demo demo = new Demo();
        String output = console(demo.app, "2\nalice@test.local\nSecret123\n"
                + "4\n2\n" + demo.product + "\ntwo\n4\n1\n13\n0\n");
        check(output.contains("Error: Quantity must be a whole number"));
        check(!output.contains("For input string"));
        check(output.contains("Total: 0.00"));
    }

    private static void amounts() {
        Demo demo = new Demo();
        String output = console(demo.app, "6\n2\n\nabc\n0\n");
        check(output.contains("Error: Minimum price must be a decimal amount"));
        String negative = console(demo.app, "6\n2\n\n-1\n0\n");
        check(negative.contains("Error: Amount must be nonnegative with at most two decimals"));
    }

    private static void checkoutWithoutAddress() {
        Demo demo = new Demo();
        demo.app.accounts().register("Dan", "dan@test.local", null, "Secret123");
        String output = console(demo.app, "2\ndan@test.local\nSecret123\n"
                + "4\n2\n" + demo.product + "\n1\n5\n7\nn\n13\n0\n");
        check(output.contains("Error: Add a delivery address before checkout"));
        String admin = demo.app.accounts().login("admin@demo.local", "AdminPass123");
        check(demo.app.orders().allOrders(admin, null).isEmpty());
    }

    private static void registration() {
        Demo demo = new Demo();
        String output = console(demo.app, "1\nErin\nerin@test.local\n\nErinPass1\n0\n");
        check(output.contains("Registered user: "));
        check(output.contains("SAVE this single-use recovery code in a private location: "));
        check(!output.contains("CUSTOMER:"));
    }

    private static final class Demo {
        final StoreApplication app = new StoreApplication(
                Clock.fixed(Instant.parse("2026-12-20T10:00:00Z"), ZoneOffset.UTC));
        final String product;

        Demo() {
            String admin = app.accounts().login("admin@demo.local", "AdminPass123");
            String category = app.catalog().createCategory(admin, "Books");
            product = app.catalog().createProduct(admin, new ProductDraft("Java Book",
                    "Software design", Money.of("20.50"), "Press", category, List.of(), 5));
            app.accounts().logout(admin);
            app.accounts().register("Alice", "alice@test.local", null, "Secret123");
        }
    }

    private static String console(StoreApplication app, String input) {
        InputStream oldInput = System.in;
        PrintStream oldOutput = System.out;
        ByteArrayOutputStream captured = new ByteArrayOutputStream();
        try {
            System.setIn(new ByteArrayInputStream(input.getBytes(StandardCharsets.UTF_8)));
            System.setOut(new PrintStream(captured, true, StandardCharsets.UTF_8));
            app.newConsole().run();
        } finally {
            System.setIn(oldInput);
            System.setOut(oldOutput);
        }
        return captured.toString(StandardCharsets.UTF_8);
    }

    private static void run(String name, Runnable scenario) {
        scenario.run();
        scenarios++;
        System.out.println("PASS: " + name);
    }

    private static void check(boolean condition) {
        if (!condition) {
            throw new AssertionError("Controller check failed: " + (checks + 1));
        }
        checks++;
    }
}
