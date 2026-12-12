package com.slewis.assettracker.ui;

import com.slewis.assettracker.db.DataAccessException;
import com.slewis.assettracker.model.Asset;
import com.slewis.assettracker.model.AssetStatus;
import com.slewis.assettracker.model.AssetType;
import com.slewis.assettracker.model.Assignment;
import com.slewis.assettracker.model.Employee;
import com.slewis.assettracker.model.Priority;
import com.slewis.assettracker.model.Ticket;
import com.slewis.assettracker.report.Report;
import com.slewis.assettracker.report.ReportService;
import com.slewis.assettracker.service.AssetService;
import com.slewis.assettracker.service.BusinessRuleException;
import com.slewis.assettracker.service.EmployeeService;
import com.slewis.assettracker.service.TicketService;

import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/** Menu-driven front end. It only talks to the service layer, never to DAOs or SQL. */
public class ConsoleApp {
    private static final DateTimeFormatter SHORT_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final InputReader input;
    private final PrintStream out;
    private final AssetService assets;
    private final EmployeeService employees;
    private final TicketService tickets;
    private final ReportService reports;
    private final Clock clock;

    public ConsoleApp(InputReader input, PrintStream out, AssetService assets, EmployeeService employees,
                      TicketService tickets, ReportService reports, Clock clock) {
        this.input = input;
        this.out = out;
        this.assets = assets;
        this.employees = employees;
        this.tickets = tickets;
        this.reports = reports;
        this.clock = clock;
    }

    public void run() {
        try {
            while (true) {
                out.println();
                out.println("==== IT Asset Tracker ====");
                out.println(" 1) Assets\n 2) Check out / return\n 3) Tickets\n 4) Employees\n 5) Reports\n 0) Exit");
                switch (input.integer("Choose: ", 0, 5)) {
                    case 1 -> assetMenu();
                    case 2 -> assignmentMenu();
                    case 3 -> ticketMenu();
                    case 4 -> employeeMenu();
                    case 5 -> reportMenu();
                    default -> {
                        out.println("Goodbye.");
                        return;
                    }
                }
            }
        } catch (InputReader.InputClosedException e) {
            out.println();
            out.println("Input closed. Goodbye.");
        }
    }

    private void assetMenu() {
        out.println("\n--- Assets ---");
        out.println(" 1) List all\n 2) List by status\n 3) Look up by tag\n 4) Add asset\n"
                + " 5) Send to repair\n 6) Back from repair\n 7) Retire asset\n 0) Back");
        switch (input.integer("Choose: ", 0, 7)) {
            case 1 -> attempt(() -> printAssets("All assets", assets.listAll()));
            case 2 -> attempt(() -> {
                AssetStatus status = input.choice("Status", AssetStatus.class);
                printAssets("Assets with status " + status, assets.listByStatus(status));
            });
            case 3 -> attempt(this::showAsset);
            case 4 -> attempt(this::addAsset);
            case 5 -> attempt(() -> {
                assets.sendToRepair(input.required("Asset tag: "));
                out.println("Asset marked IN_REPAIR.");
            });
            case 6 -> attempt(() -> {
                assets.returnFromRepair(input.required("Asset tag: "));
                out.println("Asset is back IN_STOCK.");
            });
            case 7 -> attempt(() -> {
                String tag = input.required("Asset tag: ");
                if (input.confirm("Retire " + tag.toUpperCase() + "? This cannot be undone")) {
                    assets.retire(tag);
                    out.println("Asset retired.");
                }
            });
            default -> { }
        }
    }

    private void addAsset() {
        String tag = input.required("Asset tag (e.g. IT-1050): ");
        AssetType type = input.choice("Type", AssetType.class);
        String make = input.required("Make: ");
        String model = input.required("Model: ");
        String serial = input.required("Serial number: ");
        LocalDate purchased = input.date("Purchase date (YYYY-MM-DD): ", false);
        LocalDate warranty = input.date("Warranty end (YYYY-MM-DD, Enter for none): ", true);
        Asset asset = assets.addAsset(tag, type, make, model, serial, purchased, warranty);
        out.println("Added " + asset);
    }

    private void showAsset() {
        Asset a = assets.getByTag(input.required("Asset tag: "));
        out.println();
        out.println(a.getTag() + "  " + a.getType() + "  " + a.getDescription());
        out.println("  Serial:    " + a.getSerialNumber());
        out.println("  Status:    " + a.getStatus());
        out.println("  Purchased: " + a.getPurchaseDate());
        Long daysLeft = a.warrantyDaysLeft(assets.today());
        if (daysLeft == null) {
            out.println("  Warranty:  none on file");
        } else {
            out.println("  Warranty:  " + a.getWarrantyEnd()
                    + (daysLeft < 0 ? " (expired " + -daysLeft + " days ago)" : " (" + daysLeft + " days left)"));
        }
        printAssignments("Assignment history", assets.history(a.getTag()));
        printTickets("Tickets for " + a.getTag(), tickets.listForAsset(a.getId()));
    }

    private void assignmentMenu() {
        out.println("\n--- Check out / return ---");
        out.println(" 1) Check out asset to employee\n 2) Return asset\n 3) Show current assignments\n 0) Back");
        switch (input.integer("Choose: ", 0, 3)) {
            case 1 -> attempt(() -> {
                String tag = input.required("Asset tag: ");
                int employeeId = input.integer("Employee id: ", 1, Integer.MAX_VALUE);
                String note = input.optional("Note (optional): ");
                assets.checkOut(tag, employeeId, note);
                out.println(tag.toUpperCase() + " checked out to " + employees.get(employeeId).getFullName() + ".");
            });
            case 2 -> attempt(() -> {
                Assignment a = assets.checkIn(input.required("Asset tag: "));
                out.println("Returned by " + employees.get(a.getEmployeeId()).getFullName() + ". Asset is IN_STOCK.");
            });
            case 3 -> attempt(() -> printAssignments("Currently checked out", assets.currentAssignments()));
            default -> { }
        }
    }

    private void ticketMenu() {
        out.println("\n--- Tickets ---");
        out.println(" 1) List open tickets\n 2) View ticket\n 3) Open new ticket\n 4) Start work\n"
                + " 5) Add note\n 6) Close ticket\n 0) Back");
        switch (input.integer("Choose: ", 0, 6)) {
            case 1 -> attempt(() -> printTickets("Open tickets", tickets.listOpen()));
            case 2 -> attempt(() -> showTicket(tickets.get(ticketId())));
            case 3 -> attempt(() -> {
                String tag = input.required("Asset tag: ");
                int reporter = input.integer("Reporter employee id: ", 1, Integer.MAX_VALUE);
                String title = input.required("Short description: ");
                Priority priority = input.choice("Priority", Priority.class);
                Ticket t = tickets.open(tag, reporter, title, priority);
                out.println("Opened ticket #" + t.getId() + ".");
            });
            case 4 -> attempt(() -> out.println("Ticket #" + tickets.startWork(ticketId()).getId() + " is IN_PROGRESS."));
            case 5 -> attempt(() -> {
                int id = ticketId();
                tickets.addNote(id, input.required("Note: "));
                out.println("Note added.");
            });
            case 6 -> attempt(() -> {
                int id = ticketId();
                Ticket t = tickets.close(id, input.optional("Resolution note: "));
                out.println("Closed ticket #" + id + " after " + formatAge(t.age(now())) + ".");
            });
            default -> { }
        }
    }

    private void showTicket(Ticket t) {
        out.println();
        out.println("Ticket #" + t.getId() + ": " + t.getTitle());
        out.println("  Asset:     " + assets.getById(t.getAssetId()).getTag());
        out.println("  Reporter:  " + employees.get(t.getReporterId()).getFullName());
        out.println("  Priority:  " + t.getPriority() + "   Status: " + t.getStatus());
        out.println("  Opened:    " + t.getOpenedAt().format(SHORT_TIME) + " (" + formatAge(t.age(now())) + ")");
        if (t.isClosed()) {
            out.println("  Closed:    " + t.getClosedAt().format(SHORT_TIME));
            out.println("  Resolution: " + t.getResolution());
        }
        out.println("  Notes:" + (t.getNotes().isEmpty() ? " none" : "\n    " + t.getNotes().replace("\n", "\n    ")));
    }

    private void employeeMenu() {
        out.println("\n--- Employees ---");
        out.println(" 1) List employees\n 2) Add employee\n 3) Deactivate employee\n 0) Back");
        switch (input.integer("Choose: ", 0, 3)) {
            case 1 -> attempt(() -> {
                Report r = new Report("Employees", "Id", "Name", "Email", "Department", "Active");
                for (Employee e : employees.listAll()) {
                    r.addRow(e.getId(), e.getFullName(), e.getEmail(), e.getDepartment(), e.isActive() ? "yes" : "no");
                }
                out.print(TablePrinter.format(r));
            });
            case 2 -> attempt(() -> {
                Employee e = employees.add(input.required("First name: "), input.required("Last name: "),
                        input.required("Email: "), input.required("Department: "));
                out.println("Added employee #" + e.getId() + ".");
            });
            case 3 -> attempt(() -> {
                int id = input.integer("Employee id: ", 1, Integer.MAX_VALUE);
                employees.deactivate(id);
                out.println(employees.get(id).getFullName() + " deactivated.");
            });
            default -> { }
        }
    }

    private void reportMenu() {
        out.println("\n--- Reports ---");
        out.println(" 1) Assets by status\n 2) Open tickets by priority\n 3) Average time to close\n"
                + " 4) Warranties expiring soon\n 5) Export a report to CSV\n 0) Back");
        int choice = input.integer("Choose: ", 0, 5);
        if (choice == 0) {
            return;
        }
        attempt(() -> {
            if (choice == 5) {
                Report report = pickReport(input.integer("Which report (1-4)? ", 1, 4));
                Path file = Path.of(input.required("CSV file name: "));
                try {
                    report.writeCsv(file);
                    out.println("Wrote " + report.getRows().size() + " rows to " + file);
                } catch (IOException e) {
                    out.println("Could not write file: " + e.getMessage());
                }
            } else {
                out.println();
                out.print(TablePrinter.format(pickReport(choice)));
            }
        });
    }

    private Report pickReport(int choice) {
        return switch (choice) {
            case 1 -> reports.assetsByStatus();
            case 2 -> reports.openTicketsByPriority();
            case 3 -> reports.averageTimeToClose();
            default -> reports.warrantiesExpiring(input.integerOrDefault("Days ahead [30]: ", 30, 1,
                    AssetService.MAX_WARRANTY_WINDOW_DAYS));
        };
    }

    private void printAssets(String title, List<Asset> list) {
        Report r = new Report(title, "Tag", "Type", "Make/Model", "Serial", "Status", "Purchased", "Warranty end");
        for (Asset a : list) {
            r.addRow(a.getTag(), a.getType(), a.getDescription(), a.getSerialNumber(), a.getStatus(),
                    a.getPurchaseDate(), a.getWarrantyEnd() == null ? "-" : a.getWarrantyEnd());
        }
        out.println();
        out.print(TablePrinter.format(r));
    }

    private void printAssignments(String title, List<Assignment> list) {
        Report r = new Report(title, "Asset", "Employee", "Checked out", "Returned", "Note");
        for (Assignment a : list) {
            r.addRow(assets.getById(a.getAssetId()).getTag(), employees.get(a.getEmployeeId()).getFullName(),
                    a.getCheckedOutAt().format(SHORT_TIME),
                    a.isOpen() ? "-" : a.getReturnedAt().format(SHORT_TIME), a.getNote());
        }
        out.println();
        out.print(TablePrinter.format(r));
    }

    private void printTickets(String title, List<Ticket> list) {
        Report r = new Report(title, "#", "Priority", "Status", "Asset", "Title", "Age");
        for (Ticket t : list) {
            r.addRow(t.getId(), t.getPriority(), t.getStatus(), assets.getById(t.getAssetId()).getTag(),
                    t.getTitle(), formatAge(t.age(now())));
        }
        out.println();
        out.print(TablePrinter.format(r));
    }

    private int ticketId() {
        return input.integer("Ticket #: ", 1, Integer.MAX_VALUE);
    }

    private LocalDateTime now() {
        return LocalDateTime.now(clock);
    }

    static String formatAge(Duration d) {
        long hours = d.toHours();
        return hours < 48 ? hours + "h" : (hours / 24) + "d " + (hours % 24) + "h";
    }

    /** Runs one menu action and turns rule violations and bad input into a message instead of a crash. */
    private void attempt(Runnable action) {
        try {
            action.run();
        } catch (BusinessRuleException | IllegalArgumentException | IllegalStateException e) {
            out.println("Error: " + e.getMessage());
        } catch (DataAccessException e) {
            out.println("Database error: " + e.getMessage()
                    + (e.getCause() != null ? " (" + e.getCause().getMessage() + ")" : ""));
        }
    }
}
