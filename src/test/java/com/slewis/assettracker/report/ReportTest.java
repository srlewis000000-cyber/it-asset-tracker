package com.slewis.assettracker.report;

import com.slewis.assettracker.TestData;
import com.slewis.assettracker.TestData.MutableClock;
import com.slewis.assettracker.dao.jdbc.JdbcAssetDao;
import com.slewis.assettracker.dao.jdbc.JdbcAssignmentDao;
import com.slewis.assettracker.dao.jdbc.JdbcEmployeeDao;
import com.slewis.assettracker.dao.jdbc.JdbcTicketDao;
import com.slewis.assettracker.db.Database;
import com.slewis.assettracker.model.AssetType;
import com.slewis.assettracker.model.Priority;
import com.slewis.assettracker.service.AssetService;
import com.slewis.assettracker.service.TicketService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;

import static com.slewis.assettracker.TestData.TODAY;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ReportTest {

    @Test
    void csvFieldsAreQuotedOnlyWhenNeeded() {
        assertEquals("plain", Report.csvField("plain"));
        assertEquals("\"Smith, Jo\"", Report.csvField("Smith, Jo"));
        assertEquals("\"says \"\"hi\"\"\"", Report.csvField("says \"hi\""));
        assertEquals("\"line1\nline2\"", Report.csvField("line1\nline2"));
    }

    @Test
    void csvFieldsThatLookLikeFormulasAreDefused() {
        assertEquals("'=1+1", Report.csvField("=1+1"));
        assertEquals("\"'=HYPERLINK(\"\"x\"\")\"", Report.csvField("=HYPERLINK(\"x\")"));
        assertEquals("'@SUM(A1)", Report.csvField("@SUM(A1)"));
        assertEquals("'+cmd", Report.csvField("+cmd"));
        assertEquals("-10", Report.csvField("-10"), "negative numbers are data, not formulas");
        assertEquals("-2.5", Report.csvField("-2.5"));
    }

    @Test
    void rowsMustMatchHeaderCount() {
        Report r = new Report("t", "A", "B");
        assertThrows(IllegalArgumentException.class, () -> r.addRow("only one"));
    }

    @Test
    void writesCsvFile(@TempDir Path dir) throws IOException {
        Report r = new Report("Test", "Tag", "Note").addRow("IT-0001", "bad fan, loud").addRow("IT-0002", null);
        Path file = dir.resolve("out/report.csv");
        r.writeCsv(file);
        assertEquals(List.of("Tag,Note", "IT-0001,\"bad fan, loud\"", "IT-0002,"), Files.readAllLines(file));
    }

    @Test
    void reportServiceBuildsTotalsAndWeightedAverage() {
        try (Database db = TestData.freshDatabase()) {
            MutableClock clock = TestData.clockAtNineAm();
            JdbcAssetDao assetDao = new JdbcAssetDao(db);
            JdbcEmployeeDao employeeDao = new JdbcEmployeeDao(db);
            JdbcTicketDao ticketDao = new JdbcTicketDao(db);
            AssetService assets = new AssetService(db, assetDao, employeeDao, new JdbcAssignmentDao(db), clock);
            TicketService tickets = new TicketService(ticketDao, assetDao, employeeDao, clock);
            ReportService reports = new ReportService(assets, assetDao, ticketDao);

            int reporter = employeeDao.save(TestData.employee("Sam", "sam@example.com")).getId();
            assets.addAsset("IT-0001", AssetType.LAPTOP, "Contoso", "ProBook", "S1", TODAY, TODAY.plusDays(7));
            assets.addAsset("IT-0002", AssetType.PHONE, "Tailspin", "Desk 300", "S2", TODAY, null);

            // two HIGH tickets closed after 2h and 4h, one LOW closed after 12h, one still open
            int a = tickets.open("IT-0001", reporter, "a", Priority.HIGH).getId();
            int b = tickets.open("IT-0001", reporter, "b", Priority.HIGH).getId();
            int c = tickets.open("IT-0002", reporter, "c", Priority.LOW).getId();
            tickets.open("IT-0002", reporter, "d", Priority.CRITICAL);
            clock.advance(Duration.ofHours(2));
            tickets.close(a, "done");
            clock.advance(Duration.ofHours(2));
            tickets.close(b, "done");
            clock.advance(Duration.ofHours(8));
            tickets.close(c, "done");

            List<List<String>> avg = reports.averageTimeToClose().getRows();
            assertEquals(List.of("HIGH", "2", "3.0", "0.1"), avg.get(0));
            assertEquals(List.of("LOW", "1", "12.0", "0.5"), avg.get(1));
            assertEquals(List.of("ALL", "3", "6.0", "0.3"), avg.get(2), "(2 + 4 + 12) / 3, not the average of averages");

            List<List<String>> open = reports.openTicketsByPriority().getRows();
            assertEquals(List.of("CRITICAL", "1"), open.get(0));
            assertEquals(List.of("TOTAL", "1"), open.get(4));

            List<List<String>> status = reports.assetsByStatus().getRows();
            assertEquals(List.of("TOTAL", "2"), status.get(status.size() - 1));

            List<List<String>> warranty = reports.warrantiesExpiring(30).getRows();
            assertEquals(1, warranty.size());
            assertEquals("7", warranty.get(0).get(5));
        }
    }
}
