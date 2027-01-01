# AUT Software Design — Online Shop | Phase 3

A Java 17 console-based, in-memory online store for the Software Design Principles course at Amirkabir University of Technology (Fall 1405), supervised by Dr. Hanieh Fallah. Phase 3 reorganizes the phase-two code into a **layered architecture, Controller → Service → Repository**, with constructor-based dependency injection. No feature was added, and every phase-one/phase-two use case (US01–US36) keeps its behaviour.

## Team

| Member | Student ID | GitHub | Phase 3 tasks |
|---|---|---|---|
| Iliya Asadi | 40213405 | [iliyaasadi](https://github.com/iliyaasadi) | Stage 1 layer design tables; stage 2 repository contracts (`repository`), in-memory implementations (`repository.memory`) and repository contract tests; README, design report, traceability and test evidence. Reviews Mohammadreza's personal-branch PR. |
| Mohammadreza Sheikholeslami | 40213423 | [MohammadrezaSheikholeslami84](https://github.com/MohammadrezaSheikholeslami84) | Stage 3: services moved onto repository interfaces with constructor injection, the composition root (`bootstrap`), the `controller` layer, rules moved out of controllers, and service, controller and layer-dependency tests. Reviews Iliya's personal-branch PR. |

## Requirements and execution

Install a JDK (17 or newer) and optionally Apache Maven. No database, external payment system, third-party Java runtime library or secret credentials are required.

```sh
mvn clean test
mvn exec:java
```

Or on macOS/Linux/Git Bash using Java directly:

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
$cp = 'target/classes;target/test-classes'
java -ea -cp $cp ir.ac.aut.onlineshop.AcceptanceTests
java -ea -cp $cp ir.ac.aut.onlineshop.service.DesignContractTests
java -ea -cp $cp ir.ac.aut.onlineshop.repository.memory.RepositoryContractTests
java -ea -cp $cp ir.ac.aut.onlineshop.service.ServiceLayerTests
java -ea -cp $cp ir.ac.aut.onlineshop.ControllerLayerTests
java -ea -cp $cp ir.ac.aut.onlineshop.LayerDependencyTests
java -cp target/classes ir.ac.aut.onlineshop.Main
```

Run the tests from the project root: `LayerDependencyTests` reads the sources under `src/main/java`.

The CLI starts with seeded categories and products. The seeded **sandbox-only** administrator is `admin@demo.local` / `AdminPass123`; this is demonstration data, not a production credential. Register a new customer to exercise purchase flows. The gateway is explicitly simulated; no actual charges or external network calls occur. Data exists only for the running process.

## Package structure

```text
src/main/java/ir/ac/aut/onlineshop/
  Main.java              # entry point: composition root + demo seed + console
  bootstrap/             # StoreApplication: creates repositories, injects them into services,
                         #   hands services to controllers (the only place naming implementations)
  controller/            # CONTROLLER layer: ConsoleApp (front controller), Guest/Customer/AdminMenu
                         #   (navigation), Account/Catalog/Cart/Order/Payment/InventoryController,
                         #   Terminal (reads input and checks its form)
  service/               # SERVICE layer: use-case steps and rules; AccessControl; PaymentGateway
                         #   and PasswordHasher ports with their sandbox/PBKDF2 implementations
  repository/            # REPOSITORY contracts: 11 interfaces + DataAccessException
    memory/              # in-memory implementations, one class per interface
  model/                 # domain entities, value objects and enums (used by every layer)
src/test/java/ir/ac/aut/onlineshop/
  AcceptanceTests.java           # phase-one/two regression scenarios (unchanged logic)
  ControllerLayerTests.java      # console form checks and moved rules
  LayerDependencyTests.java      # one-way dependencies and constructor injection
  service/DesignContractTests.java, service/ServiceLayerTests.java
  repository/memory/RepositoryContractTests.java
docs/
  phase3/                # layer-design.md, repository-contracts.md, dependency-injection.md, diagrams/
  Phase3-Design-Report.pdf / .html   # phase-three report (team info on the first page)
  requirements-traceability.md
  evidence/              # recorded test output
  Phase2-*, diagrams/, SOLID-Refactoring.md   # phase-two records, kept for history
scripts/                 # test.sh, generate_phase3_diagrams.py (phase-two generators kept)
```

Allowed dependencies: `controller → service → repository ← repository.memory`, all of them → `model`; only `bootstrap` knows concrete classes. `LayerDependencyTests` enforces this on every test run.

## Phase 3 design

- **Stage 1, layer design:** every use case is split into controller (input form), service (rules and steps) and repository (data) responsibilities. See [docs/phase3/layer-design.md](docs/phase3/layer-design.md).
- **Stage 2, repository contracts:** `UserRepository`, `SessionRepository`, `RecoveryChallengeRepository`, `CategoryRepository`, `ProductRepository`, `CartRepository`, `OrderRepository`, `PaymentRepository`, `ReviewRepository`, `RatingRepository` and `InventoryChangeRepository` expose only the operations the use cases need. Single lookups return `Optional`, where empty means *searched and not found*. Lists are immutable snapshots. A read or write that cannot complete throws `DataAccessException`, so a failure is never mistaken for "not found". Searching by key or attribute happens inside the repositories. See [docs/phase3/repository-contracts.md](docs/phase3/repository-contracts.md).
- **Stage 3, dependency injection:** services receive repository interfaces through their constructors. `StoreApplication` creates one instance of each in-memory repository, shares it between the services that use the same data, and gives the services to the controllers. Controllers never touch repositories. The checkout address rule and registration with its recovery code moved from the console into services. See [docs/phase3/dependency-injection.md](docs/phase3/dependency-injection.md).

## Verification

Verified with `scripts/test.sh` (compiled with `--release 17`, run on OpenJDK 21), which compiles and runs the same six test classes that `mvn clean test` runs:

| Suite | Result |
|---|---|
| AcceptanceTests (phase one/two behaviour) | 22 scenarios, 258 assertions |
| DesignContractTests | 6 scenarios, 63 checks |
| RepositoryContractTests | 9 scenarios, 73 checks |
| ServiceLayerTests | 6 scenarios, 29 checks |
| ControllerLayerTests | 4 scenarios, 10 checks |
| LayerDependencyTests | 7 scenarios |

The CLI startup, browsing, admin login, inventory and exit smoke check also passed. See [docs/evidence/phase3-test-results.txt](docs/evidence/phase3-test-results.txt).

## Diagrams

Install Python 3 and Graphviz, then run `python3 scripts/generate_phase3_diagrams.py` to regenerate `docs/phase3/diagrams` (layers, repository wiring derived from `StoreApplication`, and the add-to-cart request flow). The phase-two diagrams and their generator describe the phase-two design and are kept unchanged as records.

## Git collaboration

Phase 3 continues the phase-two repository. The branch model is unchanged:

```text
main
`-- develop
    |-- member-40213405 (Iliya)
    |   |-- feature/layer-design
    |   |-- feature/repository-contracts
    |   `-- feature/phase3-docs
    `-- member-40213423 (Mohammadreza)
        |-- feature/service-injection
        |-- feature/controller-layer
        `-- feature/layer-tests
```

Each feature branch is merged into its owner's personal branch with a pull request. Each personal branch is merged into `develop` with a pull request that the other member reviews and approves, and `develop` is released to `main`. Feature branches are never merged directly into `develop` or `main`. Commit messages follow `<type>: <short summary>` with the types `init`, `feat`, `fix`, `style`, `refactor`, `docs`, `test` and `chore`.

Claude (Anthropic) assisted with the phase-three refactoring, tests and documentation.

See the [merged pull requests](https://github.com/MohammadrezaSheikholeslami84/AUT-Software-Design-Online-Shop-Phase2/pulls?q=is%3Apr+is%3Amerged) and the [branch list](https://github.com/MohammadrezaSheikholeslami84/AUT-Software-Design-Online-Shop-Phase2/branches).

### Phase 2 history

Codex assisted with applying patches, verifying builds, and preparing the documentation.

The [root commit](https://github.com/MohammadrezaSheikholeslami84/AUT-Software-Design-Online-Shop-Phase2/commit/13cada65b39b83a9fc346ce2252227ba9d805156) records the Phase 1 project files submitted in Courses. Feature PRs merge into `member-40213423` or `member-40213405`. Reviewed personal-branch PRs to `develop` include [#7](https://github.com/MohammadrezaSheikholeslami84/AUT-Software-Design-Online-Shop-Phase2/pull/7), [#10](https://github.com/MohammadrezaSheikholeslami84/AUT-Software-Design-Online-Shop-Phase2/pull/10), [#14](https://github.com/MohammadrezaSheikholeslami84/AUT-Software-Design-Online-Shop-Phase2/pull/14), [#17](https://github.com/MohammadrezaSheikholeslami84/AUT-Software-Design-Online-Shop-Phase2/pull/17), [#21](https://github.com/MohammadrezaSheikholeslami84/AUT-Software-Design-Online-Shop-Phase2/pull/21), [#26](https://github.com/MohammadrezaSheikholeslami84/AUT-Software-Design-Online-Shop-Phase2/pull/26), [#35](https://github.com/MohammadrezaSheikholeslami84/AUT-Software-Design-Online-Shop-Phase2/pull/35), [#37](https://github.com/MohammadrezaSheikholeslami84/AUT-Software-Design-Online-Shop-Phase2/pull/37). Release PRs from `develop` to `main` include [#15](https://github.com/MohammadrezaSheikholeslami84/AUT-Software-Design-Online-Shop-Phase2/pull/15), [#18](https://github.com/MohammadrezaSheikholeslami84/AUT-Software-Design-Online-Shop-Phase2/pull/18), [#22](https://github.com/MohammadrezaSheikholeslami84/AUT-Software-Design-Online-Shop-Phase2/pull/22), [#27](https://github.com/MohammadrezaSheikholeslami84/AUT-Software-Design-Online-Shop-Phase2/pull/27), [#42](https://github.com/MohammadrezaSheikholeslami84/AUT-Software-Design-Online-Shop-Phase2/pull/42).

The payment activity and verification records were aligned in feature PR [#43](https://github.com/MohammadrezaSheikholeslami84/AUT-Software-Design-Online-Shop-Phase2/pull/43). See the full [personal-branch integrations](https://github.com/MohammadrezaSheikholeslami84/AUT-Software-Design-Online-Shop-Phase2/pulls?q=is%3Apr+is%3Amerged+base%3Adevelop) and [releases from develop to main](https://github.com/MohammadrezaSheikholeslami84/AUT-Software-Design-Online-Shop-Phase2/pulls?q=is%3Apr+is%3Amerged+base%3Amain+head%3Adevelop). The [branch list](https://github.com/MohammadrezaSheikholeslami84/AUT-Software-Design-Online-Shop-Phase2/branches) shows the feature branches retained for review.
