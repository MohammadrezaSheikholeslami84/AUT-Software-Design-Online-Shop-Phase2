# SOLID audit — Phase 2

This is an implementation audit, not a claim that every possible future change is covered. The original phase-one CLI and domain APIs remain unchanged. The source is the submitted ZIP, the official phase 2 brief, week05-solid, software_architecture and the course's original 36 stories.

| Principle | Evidence in the baseline | Phase-two decision | Verification / boundary |
|---|---|---|---|
| SRP | AccountService owned registration, login, profile, addresses and backup-code lifecycle including random generation, expiry and session invalidation. | Extract `RecoveryService`; retain AccountService as account-facing API, delegate three recovery methods; share contact matching through `ContactDirectory`. | Original US04 recovery and CLI tests; no behavior or public signature change. Account facade still orchestrates related account use cases. |
| OCP | `CatalogService.sort` selected five concrete comparators in a switch. | `ProductSorter` consumes an immutable registry of Comparator strategies supplied by StoreApplication. Sorting algorithm stays stable while policies are replaced. | Existing sort regression; injected custom comparator tests, deterministic ID tie-breaker, immutable result. New public menu choices still require updating the enum/UI/registration; not universal closure. |
| LSP | PaymentGateway and PasswordHasher already had interfaces; no unsupported subclass behavior was observed. | Retain interfaces, document preconditions, postconditions and stable result behavior. Test a different PaymentGateway implementation through the same PaymentService. No artificial domain inheritance. | SimulatedPaymentGateway and ScriptedGateway both execute the same purchase test; pending result, exact amount, stable success, unknown ref, stock. Hasher verifies matching digest; invalid input contracts. |
| ISP | Services were handed the entire concrete InMemoryStore, including unrelated collections. | Nine client-owned storage contracts: AccessControlData, AccountData, RecoveryData, CartData, CatalogData, InventoryData, OrderData, PaymentData, ReviewData. Each declares only operations called by its client. | Compare each interface to actual calls; storage snapshot checks. No service references unrelated storage fields. One adapter implements multiple contracts intentionally; no unnecessary interface per method. |
| DIP | StoreApplication wired services, but each service held concrete storage and used its raw maps and clock. | Inject the client-owned contract and Clock into relevant services; private Maps in InMemoryStore implement contracts. Keep PaymentGateway and PasswordHasher abstractions; concrete construction occurs in StoreApplication. | javac, full regression suite, alternate gateway; dependency diagrams. Stable domain objects and JDK utilities are not wrapped without justification. |

**DIP boundary.** `PaymentService` uses `OrderService` for ownership checks and order lookup, and `InventoryService` to reserve or release stock. These injected collaborators keep existing business rules in their owning services. The current composition has one implementation of each service. Data access and the payment gateway already use interfaces, and `StoreApplication` selects the simulator for the default CLI sandbox.

## Architecture and abstraction

- Main and StoreApplication are composition/bootstrap. Presentation consumes services and domain value types; the CLI's direct simulator calls are explicitly sandbox tooling, not an actual financial integration.
- Model classes remain independent of services and CLI. Application rules remain in service or domain methods. No database or network service is introduced.
- The in-memory adapter is a persistence implementation detail within `service`, not a separate deployed tier, in accordance with Phase 1 Part 2.
- Collection snapshots cannot be modified by a caller; entity objects remain managed by the domain. Persistence replacement requires the same identity/update contract, not merely a matching method signature. This is intentional for this single-process, single-threaded exercise; a durable repository would need an explicit persistence/transaction policy.
- Existing domain checkRep methods, immutable record values, role/ownership checks, gateway verification, stock validation and payment invariants are retained. The phase-one report remains historical; `Phase2-Design-Report.pdf` describes the new implementation.

## Tests and limits

On JDK 17, `mvn clean test` ran both suites and ended with `BUILD SUCCESS`: 21 acceptance scenarios with 252 assertions and 4 design scenarios with 35 checks. The same suites passed through `scripts/test.sh` in Windows Git Bash. The original acceptance tests were unchanged. Neither test suite is a formal proof of every future implementation's LSP or of every possible input. The project remains a teaching demonstration; production auth, durable transactions and concurrent requests are out of scope.
