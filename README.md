# AUT Software Design — Online Shop | Phase 2

A Java 17 console-based, in-memory online store for the Software Design Principles course at Amirkabir University of Technology (Fall 1405), supervised by Dr. Hanieh Fallah. The project continues the submitted phase-one implementation and preserves its public use cases: account and recovery, products and categories, cart, checkout, simulated payments, order history, stock, reviews, ratings and administration.

## Team

| Member | Student ID | GitHub | Phase 2 contributions |
|---|---|---|---|
| Mohammadreza Sheikholeslami | 40213423 | [MohammadrezaSheikholeslami84](https://github.com/MohammadrezaSheikholeslami84) | Recovery refactor, storage contracts, sort policies, design tests, Java style, and test tooling. Reviewed the UML and documentation in [PR #10](https://github.com/MohammadrezaSheikholeslami84/AUT-Software-Design-Online-Shop-Phase2/pull/10). |
| Iliya Asadi | 40213405 | [iliyaasadi](https://github.com/iliyaasadi) | UML and editable diagram sources, design report, requirements traceability, and verification evidence. Validated the Git Bash test runner fix ([PR #12](https://github.com/MohammadrezaSheikholeslami84/AUT-Software-Design-Online-Shop-Phase2/pull/12)) and the UTF-8 UML generator fix ([PR #13](https://github.com/MohammadrezaSheikholeslami84/AUT-Software-Design-Online-Shop-Phase2/pull/13)). Reviewed the design and tooling changes in [PR #7](https://github.com/MohammadrezaSheikholeslami84/AUT-Software-Design-Online-Shop-Phase2/pull/7). |

## Requirements and execution

Install a JDK (17 or newer) and optionally Apache Maven. No database, external payment system, third-party Java runtime library or secret credentials are required.

```sh
mvn clean test
mvn exec:java
```

Or on macOS/Linux using Java directly:

```sh
./scripts/test.sh
java -cp target/classes ir.ac.aut.onlineshop.Main
```

Windows PowerShell alternative (no Maven):

```powershell
New-Item -ItemType Directory -Force target/classes,target/test-classes | Out-Null
$main = Get-ChildItem src/main/java -Recurse -Filter *.java | ForEach-Object FullName
$tests = Get-ChildItem src/test/java -Recurse -Filter *.java | ForEach-Object FullName
javac --release 17 -parameters -encoding UTF-8 -d target/classes $main
javac --release 17 -parameters -encoding UTF-8 -cp target/classes -d target/test-classes $tests
java -ea -cp 'target/classes;target/test-classes' ir.ac.aut.onlineshop.AcceptanceTests
java -ea -cp 'target/classes;target/test-classes' ir.ac.aut.onlineshop.service.DesignContractTests
java -cp target/classes ir.ac.aut.onlineshop.Main
```

The CLI starts with seeded categories and products. The seeded **sandbox-only** administrator is `admin@demo.local` / `AdminPass123`; this is demonstration data, not a production credential. Register a new customer to exercise purchase flows. The gateway is explicitly simulated; no actual charges or external network calls occur. Data exists only for the running process.

## Structure

```text
src/main/java/ir/ac/aut/onlineshop/
  Main.java         # entry point, demo seed
  cli/              # terminal input and presentation
  model/            # domain objects; no dependency on service or CLI
  service/          # use cases, narrow storage contracts, in-memory adapter
src/test/java/      # original acceptance tests + design contract tests
docs/
  diagrams/         # editable DOT/SVG and class inventory
  evidence/         # actual test execution logs
  Phase2-Design-Report.pdf
  Phase2-Design-Report.html
  requirements-traceability.md
  SOLID-Refactoring.md
  presentation-guide.md
scripts/            # run tests and regenerate diagrams
Domain-Model.pdf    # historical phase-one report (not the current design)
pom.xml
.gitignore
```

## Phase 2 design

- `AccountService` retains its public API and delegates recovery to `RecoveryService`.
- Use-case-specific storage interfaces are owned by consumers; `InMemoryStore` implements them using private maps and returns immutable list snapshots. Managed entities retain identity, and their domain methods control state changes. No external storage tier is introduced.
- `ProductSorter` receives comparator policies at composition time instead of selecting them inside `CatalogService`. Existing five `SortOption` choices remain unchanged.
- `PasswordHasher` and `PaymentGateway` remain abstractions. Explicit behavioral contracts and tests cover substitutability, validation, stable verification and in-memory storage semantics.
- `ConsoleApp` wires and dispatches focused menu classes. Menu choices, prompts and domain behavior are preserved.
- `StoreApplication(Clock, PaymentGateway)` accepts alternate gateways. The default CLI retains the simulator and displays settlement controls only for it. The original acceptance scenarios and assertions still run.

## Verification

Verified with OpenJDK 17 and `mvn clean test`: 21 acceptance scenarios / 252 assertions and 4 design scenarios / 35 checks passed. The CLI startup and exit smoke check also passed. See `docs/evidence/` for the original test evidence.

## Diagrams

Install Python 3 and Graphviz to regenerate the DOT-based diagrams and detailed SVG class diagrams. Compile first and run:

```sh
python3 scripts/generate_diagrams.py target/classes
```

The class diagrams have separate association/dependency views and detailed classifier sheets to preserve readability. The three dense figures use the editable SVG layout generated by scripts/layout_uml.py; their DOT files retain the logical graph. The object view uses aliases for runtime-generated IDs. The report and SVG sequence diagram cover a simulated payment; no external system or server is implied.

## Git collaboration

Codex assisted with applying patches, verifying builds, and preparing the documentation.

The [root commit](https://github.com/MohammadrezaSheikholeslami84/AUT-Software-Design-Online-Shop-Phase2/commit/13cada65b39b83a9fc346ce2252227ba9d805156) records the Phase 1 project files submitted in Courses. Feature PRs merge into `member-40213423` or `member-40213405`. [PR #7](https://github.com/MohammadrezaSheikholeslami84/AUT-Software-Design-Online-Shop-Phase2/pull/7), [PR #10](https://github.com/MohammadrezaSheikholeslami84/AUT-Software-Design-Online-Shop-Phase2/pull/10), [PR #14](https://github.com/MohammadrezaSheikholeslami84/AUT-Software-Design-Online-Shop-Phase2/pull/14), and [PR #17](https://github.com/MohammadrezaSheikholeslami84/AUT-Software-Design-Online-Shop-Phase2/pull/17) merged the reviewed personal branches into `develop`. [PR #15](https://github.com/MohammadrezaSheikholeslami84/AUT-Software-Design-Online-Shop-Phase2/pull/15) promoted `develop` to `main`, followed by [PR #18](https://github.com/MohammadrezaSheikholeslami84/AUT-Software-Design-Online-Shop-Phase2/pull/18).

Track follow-up [personal-branch integrations](https://github.com/MohammadrezaSheikholeslami84/AUT-Software-Design-Online-Shop-Phase2/pulls?q=is%3Apr+base%3Adevelop) and [releases from develop to main](https://github.com/MohammadrezaSheikholeslami84/AUT-Software-Design-Online-Shop-Phase2/pulls?q=is%3Apr+base%3Amain+head%3Adevelop). The [branch list](https://github.com/MohammadrezaSheikholeslami84/AUT-Software-Design-Online-Shop-Phase2/branches) shows the feature branches retained for review.
