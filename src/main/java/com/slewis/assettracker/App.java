package com.slewis.assettracker;

import com.slewis.assettracker.dao.AssetDao;
import com.slewis.assettracker.dao.AssignmentDao;
import com.slewis.assettracker.dao.EmployeeDao;
import com.slewis.assettracker.dao.TicketDao;
import com.slewis.assettracker.dao.jdbc.JdbcAssetDao;
import com.slewis.assettracker.dao.jdbc.JdbcAssignmentDao;
import com.slewis.assettracker.dao.jdbc.JdbcEmployeeDao;
import com.slewis.assettracker.dao.jdbc.JdbcTicketDao;
import com.slewis.assettracker.db.DataAccessException;
import com.slewis.assettracker.db.Database;
import com.slewis.assettracker.report.ReportService;
import com.slewis.assettracker.service.AssetService;
import com.slewis.assettracker.service.EmployeeService;
import com.slewis.assettracker.service.TicketService;
import com.slewis.assettracker.ui.ConsoleApp;
import com.slewis.assettracker.ui.InputReader;

import java.nio.file.Path;
import java.time.Clock;

/**
 * Entry point. Opens (or creates) the SQLite file, wires the layers together and starts the menu.
 *
 * <pre>
 * Usage: java -jar it-asset-tracker.jar [--db FILE] [--seed] [--echo]
 *   --db FILE  database file to use (default: asset-tracker.db)
 *   --seed     load the sample data if the database is empty
 *   --echo     print each input line, handy when piping a script of commands
 * </pre>
 */
public final class App {
    private App() {
    }

    public static void main(String[] args) {
        Path dbFile = Path.of("asset-tracker.db");
        boolean seed = false;
        boolean echo = false;
        for (int i = 0; i < args.length; i++) {
            switch (args[i]) {
                case "--db" -> {
                    if (i + 1 >= args.length) {
                        usage("--db needs a file name");
                        return;
                    }
                    dbFile = Path.of(args[++i]);
                }
                case "--seed" -> seed = true;
                case "--echo" -> echo = true;
                case "--help", "-h" -> {
                    usage(null);
                    return;
                }
                default -> {
                    usage("Unknown option " + args[i]);
                    return;
                }
            }
        }

        try (Database db = Database.openFile(dbFile)) {
            db.initSchema();
            if (seed) {
                if (db.isEmpty()) {
                    db.loadSampleData();
                    System.out.println("Loaded sample data into " + dbFile);
                } else {
                    System.out.println("Database already has data, skipping --seed.");
                }
            }
            Clock clock = Clock.systemDefaultZone();
            AssetDao assetDao = new JdbcAssetDao(db);
            EmployeeDao employeeDao = new JdbcEmployeeDao(db);
            AssignmentDao assignmentDao = new JdbcAssignmentDao(db);
            TicketDao ticketDao = new JdbcTicketDao(db);

            AssetService assetService = new AssetService(db, assetDao, employeeDao, assignmentDao, clock);
            EmployeeService employeeService = new EmployeeService(employeeDao, assignmentDao);
            TicketService ticketService = new TicketService(ticketDao, assetDao, employeeDao, clock);
            ReportService reportService = new ReportService(assetService, assetDao, ticketDao);

            InputReader input = new InputReader(System.in, System.out, echo);
            new ConsoleApp(input, System.out, assetService, employeeService, ticketService, reportService, clock).run();
        } catch (DataAccessException e) {
            System.err.println(e.getMessage() + ": " + e.getCause().getMessage());
            System.exit(1);
        }
    }

    private static void usage(String error) {
        if (error != null) {
            System.err.println(error);
        }
        System.err.println("Usage: java -jar it-asset-tracker.jar [--db FILE] [--seed] [--echo]");
    }
}
