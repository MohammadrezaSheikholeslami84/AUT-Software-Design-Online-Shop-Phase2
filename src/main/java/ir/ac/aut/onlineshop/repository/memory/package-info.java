/**
 * In-memory implementations of the repository contracts.
 *
 * <p>Each class keeps its entities in insertion-ordered maps and returns immutable list
 * snapshots. Data lives only while the process runs. Nothing here holds use-case rules:
 * the classes store, find and record entities, and services decide what to do with the
 * results. A single instance of each class is created at start-up and shared by every
 * service that needs the same data.
 */
package ir.ac.aut.onlineshop.repository.memory;
