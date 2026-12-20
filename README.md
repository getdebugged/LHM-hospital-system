# LHM Practice Management System - UC-01

Java console implementation of the use case **UC-01 Process Appointment and Review
Medical Record** for LH Medical (LHM), based on the Assignment 1 UML models
(use case, class diagram, sequence diagram, Bridge pattern and component diagram).

## Requirements

- JDK 17 or later (`java -version` and `javac -version` should both work)
- No other libraries are needed to run the program.
- Maven (built into NetBeans, IntelliJ and Eclipse) is needed only for the Task 3 tests;
  it downloads JUnit 5 and JaCoCo automatically the first time (internet needed once).

## How to run

**Windows**

    run.bat          (menu)
    run.bat --all    (runs all 8 scenarios)
    run.bat --ocl    (Task 2: prints the OCL and checks every constraint)

**macOS / Linux**

    ./run.sh
    ./run.sh --all
    ./run.sh --ocl

**Manually**

    javac --release 17 -d build/classes $(find src/main/java -name "*.java")
    java -cp build/classes lhm.app.Main --all

**IntelliJ IDEA / Eclipse / NetBeans**: open the folder as a Maven project
(`pom.xml`) and run `lhm.app.Main`.

The allergy summary PDF from scenario 4 is written to `output/`.

## Scenarios in the menu

| No. | Scenario | Use case flow |
|---|---|---|
| 1 | Existing client, online booking | Main success scenario |
| 2 | New client, records imported from partner hospital | A + C |
| 3 | First-time client, no history anywhere | B |
| 4 | Complex treatment, allergies flagged, report to PDF | C + E + Bridge |
| 5 | No practitioner free, client accepts another slot | D1, D2 |
| 6 | No practitioner free, client declines | D3 (failure) |
| 7 | New client does not consent to import | A6 |
| 8 | Legacy archive down, retried 3 times | F |
| 10 | Task 2 OCL demo: every invariant, pre- and postcondition checked with a valid and an invalid call | - |
| 11 | Task 2: print the business rules and OCL statements | - |

## Packages

| Package | Contents | Assignment 1 component |
|---|---|---|
| `lhm.app` | `Main` console front end | ClientPortal / PractitionerWorkstation |
| `lhm.system` | `ILHMSystem`, `LHMSystem` (system class), request and outcome | SystemFacade |
| `lhm.service` | Service interfaces and their implementations | PatientRegistry, AppointmentManager, PractitionerAllocator, NotificationService, MedicalHistoryManager, ReportService |
| `lhm.model` | Domain classes and enumerations from the class diagram | (inside the services) |
| `lhm.report` | Bridge pattern: `HistoryReport` hierarchy and `ReportOutput` hierarchy | ReportService, ReportOutputs |
| `lhm.external` | `ExternalRecordSource` and its implementations, legacy adapter | ExternalRecordGateway |
| `lhm.exception` | Business exceptions | - |
| `lhm.data` | `SampleData` seed data | - |
| `lhm.util` | `IdGenerator`, `ConsoleLog` | - |
| `lhm.ocl` | Task 2: `OclConstraint` (catalogue of all OCL statements), `Ocl` (runtime checker), `InvariantChecker`, `OclResult` | - |

## Task 2 - OCL

The OCL statements for UC-01 are listed in `lhm.ocl.OclConstraint` (15 invariants,
15 operation contracts with `pre`/`post`). Each operation with a contract checks its
precondition before changing anything and its postcondition before returning, through
`Ocl.check(...)`; a broken rule throws `lhm.exception.OclViolationException` naming the
constraint id (e.g. PRE-06). `InvariantChecker` evaluates the invariants on every object
of a running system. Menu option 10 (or `--ocl`) demonstrates all of them;
`ocl-demo-output.txt` is a saved run.

## Task 3 - Testing

197 JUnit 5 tests live in `src/test/java`, in the same packages as the code they test:

| Test class | What it tests |
|---|---|
| `lhm.model.*Test` | Domain classes, inheritance/polymorphism, PRE/POST-03, 05, 06, 07, 08, 09, 10, 11, 12, 13, 14 |
| `lhm.ocl.OclTest` | `Ocl.check`, `implies` truth table, the OCL catalogue (43 constraints) |
| `lhm.ocl.InvariantCheckerTest` | INV-01 to INV-15: hold on a running system, violations are detected |
| `lhm.service.*Test` | Each service on its own, PRE/POST-01, 02, 04, 15, flows A, B, C, D, E, F |
| `lhm.external.ExternalSourceAdapterTest` | Adapter pattern (legacy archive) and partner hospital source |
| `lhm.report.BridgeReportTest` | Bridge pattern: every report type with every output, PDF file content |
| `lhm.system.LHMSystemIntegrationTest` | The whole UC-01 through the facade: the 8 scenarios and exception flows |
| `lhm.util.IdGeneratorTest` | Id generation |
| `lhm.testdata.TestData` | Seed/test data shared by all tests (not a test itself) |

**Run the tests**

- **NetBeans**: right-click the project > **Test** (or press **Alt+F6**). Results appear in
  the *Test Results* window. To run one class, open it and press **Ctrl+F6** (Test File).
- **IntelliJ / Eclipse**: right-click `src/test/java` > Run 'All Tests' / Run As > JUnit Test.
- **Command line**: `mvn test`

After `mvn test` the code coverage report is in `target/site/jacoco/index.html`
(96% of lines and 84% of branches, not counting the console menu in `lhm.app`).
`test-output.txt` is a saved `mvn test` run (197 tests, 0 failures).
