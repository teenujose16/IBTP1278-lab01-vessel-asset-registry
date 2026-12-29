# vessel-registry

Maven/Java 21 project modeling a maritime vessel asset registry with inheritance, generics, a validated synthetic fleet CSV importer, Stream-based analytical reports, custom checked/unchecked exceptions, asynchronous JSON/CSV exports via `CompletableFuture`, and JUnit 5 unit tests.

> All records in `src/main/resources/fleet-data.csv` (15 vessels, 28 equipment items, 60 maintenance jobs) are **synthetic/fictitious**.

## Run Steps

### Prerequisites
- JDK 21 or newer
- Apache Maven 3.9+ (required to run `mvn test` with JUnit 5)

### Run tests (Maven)
```bash
mvn test
```

### Compile and run the report app (Maven)
```bash
mvn compile
java -cp target/classes com.vesselregistry.FleetReportApp 2026-12-22 target/reports
```

### Compile and run without Maven (`javac` / `java`)
```bash
mkdir -p target/classes
javac --release 21 -Xlint:all -Werror -d target/classes \
  src/main/java/com/vesselregistry/*.java \
  src/main/java/com/vesselregistry/domain/*.java \
  src/main/java/com/vesselregistry/exception/*.java \
  src/main/java/com/vesselregistry/repository/*.java \
  src/main/java/com/vesselregistry/io/*.java \
  src/main/java/com/vesselregistry/report/*.java
cp src/main/resources/fleet-data.csv target/classes/fleet-data.csv
java -cp target/classes com.vesselregistry.FleetReportApp 2026-12-22 target/reports
```

Arguments are optional:
- `args[0]` — reference `asOfDate` in ISO-8601 format (defaults to `LocalDate.now()`)
- `args[1]` — output directory for async exports (defaults to `target/reports`)

The app prints all four reports to stdout and concurrently writes:
- `<exportDir>/fleet-reports.json`
- `<exportDir>/fleet-reports.csv`

## Class Diagram

```mermaid
classDiagram
    class Vessel {
        <<abstract>>
        -ImoNumber imoNumber
        -String name
        -VesselType vesselType
        -double deadweightTonnage
        -int yearBuilt
        -LocalDate lastDryDockDate
        -List~Equipment~ equipment
        +addEquipment(Equipment) void
        +removeEquipment(UUID) boolean
        +recordDryDock(LocalDate) void
        +isDueForDryDock(LocalDate) boolean
        +getCargoVolumeCubicMeters()* double
        +getCargoSpecification()* String
    }

    class Tanker {
        -double liquidCapacityCubicMeters
        -boolean doubleHull
        -String cargoGrade
        +getCargoVolumeCubicMeters() double
        +getCargoSpecification() String
    }

    class BulkCarrier {
        -int cargoHoldCount
        -double grainCapacityCubicMeters
        -boolean geared
        +getCargoVolumeCubicMeters() double
        +getCargoSpecification() String
    }

    class ImoNumber {
        <<record>>
        +String value
        +parse(String) ImoNumber
    }

    class VesselType {
        <<enumeration>>
        TANKER
        BULK_CARRIER
        CONTAINER
        GENERAL_CARGO
    }

    class JobStatus {
        <<enumeration>>
        SCHEDULED
        IN_PROGRESS
        COMPLETED
        CANCELLED
        +isTerminal() boolean
        +canTransitionTo(JobStatus) boolean
    }

    class Equipment {
        -UUID id
        -String name
        -String serialNumber
        -String category
        -LocalDate installedDate
    }

    class MaintenanceJob {
        -UUID id
        -ImoNumber vesselImo
        -UUID equipmentId
        -String description
        -LocalDate scheduledDate
        -BigDecimal cost
        -JobStatus status
        -LocalDate completedDate
        +start() void
        +complete(LocalDate) void
        +cancel() void
        +isOverdue(LocalDate) boolean
    }

    class Repository~T, ID~ {
        <<interface>>
        +save(T) T
        +findById(ID) Optional~T~
        +findAll() List~T~
        +existsById(ID) boolean
        +deleteById(ID) boolean
        +count() long
    }

    class InMemoryRepository~T, ID~ {
        -Map~ID, T~ store
        -Function~T, ID~ idExtractor
    }

    class InvalidImoNumberException {
        <<exception>>
        -String invalidValue
        +getInvalidValue() String
    }

    class VesselNotFoundException {
        <<exception>>
        -ImoNumber imoNumber
        +getImoNumber() ImoNumber
    }

    class CsvValidationException {
        <<exception>>
        -List~String~ errors
        +getErrors() List~String~
    }

    class FleetData {
        <<record>>
        +Repository~Vessel, ImoNumber~ vessels
        +Repository~Equipment, UUID~ equipment
        +Repository~MaintenanceJob, UUID~ maintenanceJobs
    }

    class FleetCsvImporter {
        +importFromPath(Path) FleetData
        +importFromClasspath(String) FleetData
        +importFromReader(Reader) FleetData
    }

    class FleetReportService {
        +requireVessel(ImoNumber) Vessel
        +overdueJobsForVessel(ImoNumber, LocalDate) List~MaintenanceJob~
        +overdueJobsPerVessel(LocalDate) Map~ImoNumber, List~MaintenanceJob~~
        +maintenanceCostByVesselAndMonth() Map~ImoNumber, Map~YearMonth, BigDecimal~~
        +top5CostliestEquipment() List~EquipmentCostSummary~
        +vesselsDueForDryDock(LocalDate) List~Vessel~
    }

    class EquipmentCostSummary {
        <<record>>
        +UUID equipmentId
        +String equipmentName
        +String serialNumber
        +ImoNumber vesselImo
        +BigDecimal totalCost
    }

    class FleetReportExporter {
        +exportReportsToJsonAsync(Path, LocalDate) CompletableFuture~Path~
        +exportReportsToCsvAsync(Path, LocalDate) CompletableFuture~Path~
        +exportAllAsync(Path, Path, LocalDate) CompletableFuture~List~Path~~
    }

    Vessel <|-- Tanker
    Vessel <|-- BulkCarrier
    Vessel *-- ImoNumber
    Vessel --> VesselType
    Vessel o-- Equipment
    MaintenanceJob *-- ImoNumber
    MaintenanceJob --> JobStatus
    Repository~T, ID~ <|.. InMemoryRepository~T, ID~
    FleetData o-- Repository~T, ID~
    FleetCsvImporter ..> FleetData : produces
    FleetCsvImporter ..> InvalidImoNumberException : catches
    FleetCsvImporter ..> VesselNotFoundException : catches
    FleetCsvImporter ..> CsvValidationException : throws
    FleetReportService --> Repository~T, ID~
    FleetReportService ..> VesselNotFoundException : throws
    FleetReportService ..> EquipmentCostSummary : produces
    FleetReportExporter --> FleetReportService
    ImoNumber ..> InvalidImoNumberException : throws
```

## Dart vs. Java Constructs

| Dart Construct | Java Equivalent (in this project) | Key Difference |
| --- | --- | --- |
| `Future<T>` with `async`/`await` | `CompletableFuture<T>` (`supplyAsync`, `thenCombine`, `join`) in `FleetReportExporter` | Dart runs on a single-threaded event loop with built-in `async`/`await` syntax; Java's `CompletableFuture` dispatches tasks across a thread pool (`Executor` / `ForkJoinPool`) and composes pipelines via callbacks or `join()`. |
| Named records / immutable data classes (e.g. `({String value})`) | `record` (`ImoNumber`, `FleetData`, `EquipmentCostSummary`) | Java `record` declares a nominal, final immutable class with generated constructor, accessors, `equals`, `hashCode`, and `toString`, and supports compact constructors for validation like IMO check-digit verification. |
| `Iterable` pipelines (`.where()`, `.map()`, `.fold()`) | `Stream<T>` API (`.filter()`, `.map()`, `.collect(Collectors.groupingBy(...))`, `.reduce()`) in `FleetReportService` | Both are lazy until a terminal operation runs, but Java separates collections from `Stream` and provides rich built-in `Collectors` such as nested `groupingBy` for multi-level aggregation. |

## Why This Matters to a Ship Manager

Surfacing overdue maintenance jobs and vessels more than 30 months past their last dry-dock prevents unplanned downtime, off-hire penalties, and class or port-state compliance failures.
Tracking monthly maintenance spend per vessel alongside the top-5 costliest equipment highlights recurring reliability hotspots so budgets and spare parts go where they matter most.
Enforcing IMO check-digit validation and consistent equipment records at import time stops bad spreadsheet data from corrupting operational decisions before it enters the registry.
