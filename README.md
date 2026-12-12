# IT Asset Tracker

[![CI](https://github.com/srlewis000000-cyber/it-asset-tracker/actions/workflows/ci.yml/badge.svg)](https://github.com/srlewis000000-cyber/it-asset-tracker/actions/workflows/ci.yml)

A Java 17 console application for a small IT department. It tracks equipment, who has it,
and the support tickets filed against it. Data lives in SQLite and is accessed through JDBC.

I built it as a systems analysis + programming project: start from the problem and the use cases,
design the database, then build the code in layers (model, DAO, service, UI) with tests for the
business rules.

## Problem statement

A small IT team (two or three techs, about a hundred employees) usually tracks laptops in a
spreadsheet and tickets in a shared inbox. That breaks down quickly:

- Nobody is sure who has a laptop until they walk around and ask.
- A retired machine gets handed out again because the spreadsheet row was never updated.
- Tickets get closed with no record of what fixed them, so the same problem is solved twice.
- Warranties run out before anyone notices, and the repair ends up paid out of pocket.

This app keeps one source of truth for assets, assignments and tickets, enforces the department's
rules in code, and gives the team a few reports they can export for their manager.

## Use cases

The only actor is the **IT technician**. Employees are records in the system, not users.

| ID | Use case | Main rule(s) enforced |
|----|----------|-----------------------|
| UC-01 | Register a new asset | Tag format `IT-1234`, tag and serial must be unique, purchase date not in the future, warranty end not before purchase |
| UC-02 | Check out an asset to an employee | Asset must be IN_STOCK (not retired, not in repair, not already out). Employee must exist and be active |
| UC-03 | Return an asset | Asset must have an open assignment. Asset goes back to IN_STOCK |
| UC-04 | Send an asset to repair / back from repair | Only in-stock assets go to repair |
| UC-05 | Retire an asset | Can't retire an asset that is still assigned. Retired is final |
| UC-06 | Add an employee | Valid, unique email |
| UC-07 | Offboard (deactivate) an employee | Employee must return all equipment first |
| UC-08 | Open a ticket on an asset | Asset must exist and not be retired. Reporter must exist. Title required |
| UC-09 | Work a ticket (start work, add notes) | Only OPEN tickets can be started. Closed tickets are read-only |
| UC-10 | Close a ticket | **A resolution note is required** |
| UC-11 | View reports | Assets by status, open tickets by priority, average time to close, warranties expiring soon (default 30 days) |
| UC-12 | Export a report to CSV | Any of the four reports |

## Database design

`schema.sql` creates four tables. Foreign keys are on (`PRAGMA foreign_keys = ON` for every
connection) and there are `CHECK` constraints for every enum-like column.

```mermaid
erDiagram
    EMPLOYEE ||--o{ ASSIGNMENT : "receives"
    ASSET ||--o{ ASSIGNMENT : "is checked out in"
    ASSET ||--o{ TICKET : "has"
    EMPLOYEE ||--o{ TICKET : "reports"

    EMPLOYEE {
        int employee_id PK
        text first_name
        text last_name
        text email UK
        text department
        int active
    }
    ASSET {
        int asset_id PK
        text asset_tag UK
        text asset_type
        text make
        text model
        text serial_number UK
        text status
        text purchase_date
        text warranty_end
    }
    ASSIGNMENT {
        int assignment_id PK
        int asset_id FK
        int employee_id FK
        text checked_out_at
        text returned_at
        text note
    }
    TICKET {
        int ticket_id PK
        int asset_id FK
        int reporter_id FK
        text title
        text priority
        text status
        text notes
        text resolution
        text opened_at
        text closed_at
    }
```

Indexes:

- `ux_assignment_one_open_per_asset`: a **partial unique index** on `assignment(asset_id) WHERE returned_at IS NULL`.
  The service already refuses to check out an asset twice, but this makes it impossible at the database level too.
- `asset(status)`, `asset(warranty_end)` for the status list and the warranty report.
- `ticket(status, priority)` for the open-ticket queue, plus the foreign key columns.

Dates are stored as ISO text (`2026-03-02`, `2026-03-02 14:30:00`). They sort correctly as strings and
SQLite's `julianday()` can do math on them, which is how the average time to close is calculated in SQL.

## Class design

Layers only talk to the layer below them. The UI never sees SQL, and the DAOs never make business decisions.

```mermaid
classDiagram
    direction LR
    class ConsoleApp {
        -InputReader input
        +run()
    }
    class AssetService {
        +addAsset(tag, type, make, model, serial, purchased, warrantyEnd) Asset
        +checkOut(tag, employeeId, note) Assignment
        +checkIn(tag) Assignment
        +sendToRepair(tag)
        +retire(tag)
        +warrantiesExpiringWithin(days) List~Asset~
    }
    class TicketService {
        +open(tag, reporterId, title, priority) Ticket
        +startWork(id) Ticket
        +addNote(id, note) Ticket
        +close(id, resolution) Ticket
    }
    class EmployeeService {
        +add(first, last, email, dept) Employee
        +deactivate(id)
    }
    class ReportService {
        +assetsByStatus() Report
        +openTicketsByPriority() Report
        +averageTimeToClose() Report
        +warrantiesExpiring(days) Report
    }
    class AssetDao {
        <<interface>>
    }
    class AssignmentDao {
        <<interface>>
    }
    class EmployeeDao {
        <<interface>>
    }
    class TicketDao {
        <<interface>>
    }
    class JdbcHelper {
        +query(sql, mapper, params) List
        +insert(sql, params) int
        +update(sql, params) int
    }
    class Database {
        +inTransaction(work) T
        +initSchema()
    }

    ConsoleApp --> AssetService
    ConsoleApp --> TicketService
    ConsoleApp --> EmployeeService
    ConsoleApp --> ReportService
    ReportService --> AssetService
    AssetService --> AssetDao
    AssetService --> AssignmentDao
    AssetService --> EmployeeDao
    TicketService --> TicketDao
    EmployeeService --> EmployeeDao
    AssetDao <|.. JdbcAssetDao
    AssignmentDao <|.. JdbcAssignmentDao
    EmployeeDao <|.. JdbcEmployeeDao
    TicketDao <|.. JdbcTicketDao
    JdbcAssetDao --> JdbcHelper
    JdbcTicketDao --> JdbcHelper
    JdbcHelper --> Database
```

The domain model classes keep their fields private and only change state through methods that check
the change makes sense (for example `Ticket.close()` refuses a blank resolution and `Asset.changeStatus()`
refuses to bring back a retired asset).

```mermaid
classDiagram
    class Asset {
        -String tag
        -AssetType type
        -String serialNumber
        -AssetStatus status
        -LocalDate purchaseDate
        -LocalDate warrantyEnd
        +changeStatus(AssetStatus)
        +warrantyDaysLeft(LocalDate) Long
    }
    class Employee {
        -String email
        -boolean active
        +deactivate()
    }
    class Assignment {
        -int assetId
        -int employeeId
        -LocalDateTime checkedOutAt
        -LocalDateTime returnedAt
        +isOpen() boolean
        +markReturned(LocalDateTime)
    }
    class Ticket {
        -Priority priority
        -TicketStatus status
        -String notes
        -String resolution
        -LocalDateTime openedAt
        -LocalDateTime closedAt
        +startWork()
        +addNote(String, LocalDateTime)
        +close(String, LocalDateTime)
        +age(LocalDateTime) Duration
    }
    Assignment ..> Asset : assetId
    Assignment ..> Employee : employeeId
    Ticket ..> Asset : assetId
    Ticket ..> Employee : reporterId
```

## Project layout

```
src/main/java/com/slewis/assettracker/
  App.java                 entry point, command-line options, wiring
  model/                   Asset, Employee, Assignment, Ticket + enums
  db/                      Database (connection, schema, transactions), SqlTime, DataAccessException
  dao/                     DAO interfaces
  dao/jdbc/                JDBC implementations + JdbcHelper (PreparedStatement boilerplate)
  service/                 AssetService, EmployeeService, TicketService, BusinessRuleException
  report/                  Report (table + CSV export), ReportService
  ui/                      ConsoleApp (menus), InputReader (validated prompts), TablePrinter
src/main/resources/
  schema.sql               tables, constraints, indexes
  seed.sql                 sample data (all made up)
src/test/java/...          JUnit 5 tests, in-memory SQLite
docs/sample-warranty-report.csv
```

## Build and run

You need JDK 17 or newer and Maven 3.9+.

```
mvn verify                                          # compile, run the tests, build the jar
java -jar target/it-asset-tracker-1.0.0.jar --seed  # first run: create the db and load sample data
java -jar target/it-asset-tracker-1.0.0.jar         # later runs
```

| Option | What it does |
|--------|--------------|
| `--db FILE` | Database file to use (default `asset-tracker.db` in the current folder). Created if missing. |
| `--seed` | Load the sample data, only if the database has no assets yet. |
| `--echo` | Print each input line. Useful when piping a script of commands into the app. |

The sample data uses made-up employees (`@example.com` addresses) and fictional vendor names.
Its dates are relative to the day you seed, so the warranty report always has something in it.

Run only the tests with `mvn test`. CI runs `mvn verify` on Java 17 and 21 and then smoke tests
the jar (see `.github/workflows/ci.yml`).

## Sample session

These are pieces of real sessions against the sample data (seeded on 2026-12-11). The menus are
shown once and trimmed after that.

```
$ java -jar target/it-asset-tracker-1.0.0.jar --seed
Loaded sample data into asset-tracker.db

==== IT Asset Tracker ====
 1) Assets
 2) Check out / return
 3) Tickets
 4) Employees
 5) Reports
 0) Exit
Choose: 3

--- Tickets ---
 1) List open tickets
 2) View ticket
 3) Open new ticket
 4) Start work
 5) Add note
 6) Close ticket
 0) Back
Choose: 1

Open tickets
#  Priority  Status       Asset    Title                                     Age
-  --------  -----------  -------  ----------------------------------------  -----
3  CRITICAL  OPEN         IT-1011  Port 14 flapping on the closet switch     5h
1  HIGH      IN_PROGRESS  IT-1006  Desktop will not POST after power outage  4d 0h
2  MEDIUM    OPEN         IT-1001  Battery drains in under two hours         2d 0h
4  LOW       OPEN         IT-1009  Desk phone shows "No Service" every m...  9d 0h
```

Warranty report (Reports > 4, Enter for the default 30 days):

```
Days ahead [30]:
Warranties expiring in the next 30 days
Tag      Type     Make/Model             Status    Warranty end  Days left
-------  -------  ---------------------  --------  ------------  ---------
IT-1001  LAPTOP   Contoso ProBook 14 G3  ASSIGNED  2026-12-17    6
IT-1011  NETWORK  Northwind Switch 24P   IN_STOCK  2026-12-23    12
IT-1002  LAPTOP   Contoso ProBook 14 G3  ASSIGNED  2026-12-29    18
IT-1005  DESKTOP  Adatum WorkCenter 7    ASSIGNED  2027-01-07    27
```

IT-1012 also has a warranty ending in 9 days, but it is retired, so it is left out.

Business rules in action:

```
--- Check out / return ---
Choose: 1
Asset tag: IT-1012
Employee id: 2
Note (optional):
Error: Cannot assign IT-1012: the asset is retired.

Choose: 1
Asset tag: IT-1004
Employee id: 2
Note (optional): Loaner for training week
IT-1004 checked out to Jordan Reyes.

--- Tickets ---
Choose: 6
Ticket #: 2
Resolution note:
Error: A resolution note is required to close ticket #2.

Choose: 6
Ticket #: 2
Resolution note: Replaced battery under warranty.
Closed ticket #2 after 2d 0h.
```

Average time to close and CSV export:

```
Average time to close
Priority  Closed  Avg hours  Avg days
--------  ------  ---------  --------
CRITICAL  1       4.0        0.2
HIGH      1       6.0        0.3
MEDIUM    2       48.0       2.0
LOW       2       69.0       2.9
ALL       6       40.7       1.7

--- Reports ---
Choose: 5
Which report (1-4)? 4
Days ahead [30]:
CSV file name: warranties.csv
Wrote 4 rows to warranties.csv
```

The exported file is in [docs/sample-warranty-report.csv](docs/sample-warranty-report.csv).

## Testing

49 JUnit 5 tests. Each test class builds a fresh in-memory SQLite database from the real `schema.sql`,
so the DAO tests run the same SQL the app does.

- **DAO tests** (`JdbcDaoTest`): round trips, unique constraints, foreign keys, the one-open-assignment
  index, warranty date range edges, average close time math, transaction rollback, seed script loads.
- **Service tests** (`AssetServiceTest`, `TicketServiceTest`): every rule in the use case table.
  A fixed clock makes "today" 2026-03-02 so the date rules are deterministic.
- **Report tests**: CSV quoting, formula-injection guard, weighted average.
- **UI tests**: `InputReader` re-prompts on bad input, and `ConsoleAppTest` drives the real menus with a
  scripted session.

## Design decisions

- **PreparedStatement everywhere.** All SQL lives in constants with `?` placeholders. User input is
  never concatenated into a query. The only plain `Statement` runs the bundled `.sql` files and the
  `PRAGMA`, which contain no user input.
- **One connection.** A console app has one user, and an SQLite `:memory:` database only exists inside the
  connection that created it. Sharing one connection keeps the code simple and makes in-memory tests work.
- **Transactions for multi-step changes.** Checking out an asset updates `asset.status` and inserts an
  `assignment` row. `Database.inTransaction()` commits both or rolls back both.
- **Rules in two places on purpose.** The service layer gives friendly messages. The schema (CHECK, UNIQUE,
  FOREIGN KEY, the partial index) is the backstop if someone edits the database by hand.
- **Injected `Clock`.** Services ask the clock for "now" instead of calling `LocalDate.now()` directly,
  so tests can pin the date and move time forward to close a ticket five hours later.
- **CSV export is safe to open in Excel.** Fields are quoted per RFC 4180, and text starting with
  `=`, `+`, `-` or `@` gets a leading apostrophe so a spreadsheet won't run it as a formula.

## What I learned

- SQLite ignores `REFERENCES` unless you turn on `PRAGMA foreign_keys` for each connection. There is a
  test that inserts an assignment for an asset that doesn't exist, just to prove it is on.
- An in-memory SQLite database disappears when its connection closes, which pushed me toward the
  single shared connection design.
- Writing the use case table first made the service methods obvious. Each row became a method and each
  rule became a test.
- A partial unique index can enforce a rule like "only one open assignment per asset" that a normal
  unique constraint can't.
- The overall average time to close has to be weighted by ticket count. Averaging the per-priority
  averages gives the wrong number.
- Passing a `Clock` into the services was the easiest way to test anything involving dates.
- A CSV export can carry formula injection (OWASP calls it CSV injection), so exported text has to be
  escaped, not just quoted.

## Roadmap

- Technician logins with roles (tech vs. manager), passwords stored as salted hashes
- An audit log table that records every status change and who made it
- Import assets from a CSV file (bulk receiving)
- Scheduled warranty reminder emails
- Schema migrations with Flyway instead of a single `schema.sql`
- A small web front end on top of the same service layer
