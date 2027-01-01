/**
 * Repository layer contracts.
 *
 * <p>Each interface lists only the operations a current use case needs. All of them share
 * these rules, which hold for every caller:
 * <ul>
 *   <li><b>Input.</b> Identifiers and search values are plain values of the domain. A null
 *       or unknown identifier is not an error: lookups by it complete with an empty result.
 *       Entities passed to a write method must be non-null ({@link NullPointerException}).</li>
 *   <li><b>Successful read.</b> A single-entity lookup returns {@code Optional.of(entity)}.
 *       A list lookup returns an immutable snapshot in insertion order. Returned entities
 *       are the managed instances; their own domain methods change their state.</li>
 *   <li><b>Empty result.</b> {@code Optional.empty()} or an empty list means the lookup
 *       completed and nothing matched. It never signals a failure.</li>
 *   <li><b>Successful write.</b> After {@code save} returns, later lookups by the entity's
 *       key observe the saved state. Saving again with the same key replaces the entry.</li>
 *   <li><b>Data access failure.</b> If a read or write cannot be completed, the method throws
 *       {@link ir.ac.aut.onlineshop.repository.DataAccessException}. Nothing is returned, so
 *       a failure can never be mistaken for "not found".</li>
 * </ul>
 * How entities are stored and searched (maps, files or a database) is the implementation's
 * business; the in-memory implementations live in {@code repository.memory}.
 */
package ir.ac.aut.onlineshop.repository;
