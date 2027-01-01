package ir.ac.aut.onlineshop.controller;

import ir.ac.aut.onlineshop.service.InventoryService;
import java.io.IOException;

/** US28-US29: the administrator's inventory view, adjustments and audit history. */
final class InventoryController {
    private final InventoryService inventory;
    private final Terminal terminal;

    InventoryController(InventoryService inventory, Terminal terminal) {
        this.inventory = inventory;
        this.terminal = terminal;
    }

    void show(String sessionToken) throws IOException {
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
