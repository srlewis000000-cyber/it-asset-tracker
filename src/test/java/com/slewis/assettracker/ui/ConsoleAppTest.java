package com.slewis.assettracker.ui;

import com.slewis.assettracker.TestData;
import com.slewis.assettracker.TestData.MutableClock;
import com.slewis.assettracker.dao.jdbc.JdbcAssetDao;
import com.slewis.assettracker.dao.jdbc.JdbcAssignmentDao;
import com.slewis.assettracker.dao.jdbc.JdbcEmployeeDao;
import com.slewis.assettracker.dao.jdbc.JdbcTicketDao;
import com.slewis.assettracker.db.Database;
import com.slewis.assettracker.report.ReportService;
import com.slewis.assettracker.service.AssetService;
import com.slewis.assettracker.service.EmployeeService;
import com.slewis.assettracker.service.TicketService;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertTrue;

/** Drives the real menu with a scripted session against the sample data. */
class ConsoleAppTest {

    private static String runSession(String script) {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        PrintStream out = new PrintStream(bytes, true, StandardCharsets.UTF_8);
        try (Database db = TestData.freshDatabase()) {
            db.loadSampleData();
            MutableClock clock = TestData.clockAtNineAm();
            var assetDao = new JdbcAssetDao(db);
            var employeeDao = new JdbcEmployeeDao(db);
            var assignmentDao = new JdbcAssignmentDao(db);
            var ticketDao = new JdbcTicketDao(db);
            AssetService assets = new AssetService(db, assetDao, employeeDao, assignmentDao, clock);
            InputReader input = new InputReader(
                    new ByteArrayInputStream(script.getBytes(StandardCharsets.UTF_8)), out, false);
            new ConsoleApp(input, out, assets, new EmployeeService(employeeDao, assignmentDao),
                    new TicketService(ticketDao, assetDao, employeeDao, clock),
                    new ReportService(assets, assetDao, ticketDao), clock).run();
        }
        return bytes.toString(StandardCharsets.UTF_8);
    }

    @Test
    void ruleViolationsShowAnErrorAndTheMenuKeepsRunning() {
        String output = runSession(String.join("\n",
                "2", "1", "IT-1012", "2", "",   // try to check out the retired laptop
                "3", "6", "2", "",              // try to close ticket #2 with no resolution
                "0") + "\n");
        assertTrue(output.contains("Error: Cannot assign IT-1012: the asset is retired."), output);
        assertTrue(output.contains("Error: A resolution note is required to close ticket #2."), output);
        assertTrue(output.contains("Goodbye."));
    }

    @Test
    void checkOutAndReturnFlowWorks() {
        String output = runSession(String.join("\n",
                "2", "1", "it-1004", "6", "Loaner",
                "2", "2", "IT-1004",
                "0") + "\n");
        assertTrue(output.contains("IT-1004 checked out to Sam Okafor."), output);
        assertTrue(output.contains("Returned by Sam Okafor. Asset is IN_STOCK."), output);
    }

    @Test
    void endOfInputExitsCleanly() {
        assertTrue(runSession("5\n1\n").contains("Input closed. Goodbye."));
    }
}
