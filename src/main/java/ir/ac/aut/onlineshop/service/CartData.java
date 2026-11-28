package ir.ac.aut.onlineshop.service;

import ir.ac.aut.onlineshop.model.ShoppingCart;

/** Storage operations required by CartService.
 * Lookups return null if absent; lists are immutable snapshots of managed entities.
 * Managed domain entities retain identity and may be changed by their domain methods.
 */
interface CartData {
    ShoppingCart findCart(String key);
}
