package ir.ac.aut.onlineshop.controller;

import ir.ac.aut.onlineshop.service.CartService;
import java.io.IOException;

/** US15-US19: the customer's own cart. */
final class CartController {
    private final CartService carts;
    private final Terminal terminal;

    CartController(CartService carts, Terminal terminal) {
        this.carts = carts;
        this.terminal = terminal;
    }

    void show(String sessionToken) throws IOException {
        System.out.println("Cart: 1 View | 2 Add | 3 Change quantity | 4 Remove | 5 Clear");
        switch (terminal.ask("Choice")) {
            case "1" -> printCart(sessionToken);
            case "2" -> carts.addProduct(sessionToken, terminal.ask("Product ID"), terminal.number("Quantity"));
            case "3" -> carts.changeQuantity(
                    sessionToken, terminal.ask("Product ID"), terminal.number("New quantity"));
            case "4" -> carts.removeProduct(sessionToken, terminal.ask("Product ID"));
            case "5" -> carts.clear(sessionToken);
            default -> System.out.println("Unknown choice");
        }
    }

    void printCart(String sessionToken) {
        CartService.CartView cart = carts.view(sessionToken);
        cart.items().forEach(item -> System.out.println(item.productName() + " x "
                + item.quantity() + " @ " + item.unitPrice() + " = " + item.lineTotal()));
        System.out.println("Total: " + cart.total());
    }
}
