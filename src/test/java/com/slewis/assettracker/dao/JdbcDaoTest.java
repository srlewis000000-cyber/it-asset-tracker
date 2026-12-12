package com.slewis.assettracker.dao;

import com.slewis.assettracker.TestData;
import com.slewis.assettracker.dao.jdbc.JdbcAssetDao;
import com.slewis.assettracker.dao.jdbc.JdbcAssignmentDao;
import com.slewis.assettracker.dao.jdbc.JdbcEmployeeDao;
import com.slewis.assettracker.dao.jdbc.JdbcTicketDao;
import com.slewis.assettracker.db.DataAccessException;
import com.slewis.assettracker.db.Database;
import com.slewis.assettracker.model.Asset;
import com.slewis.assettracker.model.AssetStatus;
import com.slewis.assettracker.model.Assignment;
import com.slewis.assettracker.model.CloseTimeStat;
import com.slewis.assettracker.model.Employee;
import com.slewis.assettracker.model.Priority;
import com.slewis.assettracker.model.Ticket;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static com.slewis.assettracker.TestData.TODAY;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Runs the JDBC DAOs against a real (in-memory) SQLite database with the real schema. */
class JdbcDaoTest {
    private static final LocalDateTime NINE_AM = TODAY.atTime(9, 0);

    private Database db;
    private AssetDao assets;
    private EmployeeDao employees;
    private AssignmentDao assignments;
    private TicketDao tickets;
    private Employee avery;

    @BeforeEach
    void setUp() {
        db = TestData.freshDatabase();
        assets = new JdbcAssetDao(db);
        employees = new JdbcEmployeeDao(db);
        assignments = new JdbcAssignmentDao(db);
        tickets = new JdbcTicketDao(db);
        avery = employees.save(TestData.employee("Avery", "avery@example.com"));
    }

    @AfterEach
    void tearDown() {
        db.close();
    }

    @Test
    void savedAssetRoundTripsAllFields() {
        Asset saved = assets.save(TestData.laptop("IT-0001", "SN-1", TODAY.plusYears(1)));
        assertNotNull(saved.getId());

        Asset loaded = assets.findByTag("IT-0001").orElseThrow();
        assertEquals(saved.getId(), loaded.getId());
        assertEquals("SN-1", loaded.getSerialNumber());
        assertEquals(TODAY.minusYears(2), loaded.getPurchaseDate());
        assertEquals(TODAY.plusYears(1), loaded.getWarrantyEnd());
        assertEquals(AssetStatus.IN_STOCK, loaded.getStatus());
        assertTrue(assets.serialExists("SN-1"));
        assertFalse(assets.serialExists("SN-404"));
    }

    @Test
    void updateStatusIsPersisted() {
        Asset asset = assets.save(TestData.laptop("IT-0001", "SN-1", null));
        asset.changeStatus(AssetStatus.IN_REPAIR);
        assets.updateStatus(asset);
        assertEquals(AssetStatus.IN_REPAIR, assets.findById(asset.getId()).orElseThrow().getStatus());
    }

    @Test
    void uniqueTagIsEnforcedByTheDatabase() {
        assets.save(TestData.laptop("IT-0001", "SN-1", null));
        assertThrows(DataAccessException.class, () -> assets.save(TestData.laptop("IT-0001", "SN-2", null)));
    }

    @Test
    void countByStatusReportsZeroForUnusedStatuses() {
        assets.save(TestData.laptop("IT-0001", "SN-1", null));
        assets.save(TestData.laptop("IT-0002", "SN-2", null));
        Map<AssetStatus, Integer> counts = assets.countByStatus();
        assertEquals(2, counts.get(AssetStatus.IN_STOCK));
        assertEquals(0, counts.get(AssetStatus.RETIRED));
        assertEquals(4, counts.size());
    }

    @Test
    void warrantyQueryIsInclusiveSortedAndSkipsRetired() {
        assets.save(TestData.laptop("IT-0001", "SN-1", TODAY.plusDays(30)));
        assets.save(TestData.laptop("IT-0002", "SN-2", TODAY));
        assets.save(TestData.laptop("IT-0003", "SN-3", TODAY.plusDays(31)));
        Asset retired = assets.save(TestData.laptop("IT-0004", "SN-4", TODAY.plusDays(5)));
        retired.changeStatus(AssetStatus.RETIRED);
        assets.updateStatus(retired);

        List<Asset> found = assets.findWarrantyEndingBetween(TODAY, TODAY.plusDays(30));
        assertEquals(List.of("IT-0002", "IT-0001"), found.stream().map(Asset::getTag).toList());
    }

    @Test
    void foreignKeysAreEnforced() {
        Assignment orphan = Assignment.checkOut(999, avery.getId(), NINE_AM, null);
        assertThrows(DataAccessException.class, () -> assignments.save(orphan));
    }

    @Test
    void onlyOneOpenAssignmentPerAssetIsAllowed() {
        Asset asset = assets.save(TestData.laptop("IT-0001", "SN-1", null));
        assignments.save(Assignment.checkOut(asset.getId(), avery.getId(), NINE_AM, null));
        Assignment second = Assignment.checkOut(asset.getId(), avery.getId(), NINE_AM.plusHours(1), null);
        assertThrows(DataAccessException.class, () -> assignments.save(second));
    }

    @Test
    void returnedAssignmentIsNoLongerOpen() {
        Asset asset = assets.save(TestData.laptop("IT-0001", "SN-1", null));
        Assignment a = assignments.save(Assignment.checkOut(asset.getId(), avery.getId(), NINE_AM, "loaner"));
        assertEquals(1, assignments.countOpenByEmployee(avery.getId()));

        a.markReturned(NINE_AM.plusDays(3));
        assignments.markReturned(a);

        assertTrue(assignments.findOpenByAsset(asset.getId()).isEmpty());
        assertEquals(0, assignments.countOpenByEmployee(avery.getId()));
        Assignment history = assignments.findByAsset(asset.getId()).get(0);
        assertEquals(NINE_AM.plusDays(3), history.getReturnedAt());
        assertEquals("loaner", history.getNote());
    }

    @Test
    void openTicketsComeBackMostUrgentFirst() {
        int assetId = assets.save(TestData.laptop("IT-0001", "SN-1", null)).getId();
        tickets.save(Ticket.open(assetId, avery.getId(), "low one", Priority.LOW, NINE_AM));
        tickets.save(Ticket.open(assetId, avery.getId(), "critical one", Priority.CRITICAL, NINE_AM.plusHours(2)));
        tickets.save(Ticket.open(assetId, avery.getId(), "high one", Priority.HIGH, NINE_AM.plusHours(1)));

        List<String> titles = tickets.findOpen().stream().map(Ticket::getTitle).toList();
        assertEquals(List.of("critical one", "high one", "low one"), titles);
        assertEquals(1, tickets.countOpenByPriority().get(Priority.CRITICAL));
        assertEquals(0, tickets.countOpenByPriority().get(Priority.MEDIUM));
    }

    @Test
    void averageCloseTimeIsComputedInHoursPerPriority() {
        int assetId = assets.save(TestData.laptop("IT-0001", "SN-1", null)).getId();
        closedTicket(assetId, Priority.HIGH, 2);
        closedTicket(assetId, Priority.HIGH, 6);
        closedTicket(assetId, Priority.LOW, 30);
        tickets.save(Ticket.open(assetId, avery.getId(), "still open", Priority.LOW, NINE_AM)); // ignored

        List<CloseTimeStat> stats = tickets.averageCloseTimeByPriority();
        assertEquals(2, stats.size());
        assertEquals(new CloseTimeStat(Priority.HIGH, 2, 4.0), round(stats.get(0)));
        assertEquals(new CloseTimeStat(Priority.LOW, 1, 30.0), round(stats.get(1)));
    }

    private void closedTicket(int assetId, Priority priority, int hoursOpen) {
        Ticket t = Ticket.open(assetId, avery.getId(), "fixed", priority, NINE_AM);
        t.close("done", NINE_AM.plusHours(hoursOpen));
        tickets.save(t);
    }

    /** julianday() math is floating point, so round to 2 decimals before comparing. */
    private static CloseTimeStat round(CloseTimeStat s) {
        return new CloseTimeStat(s.priority(), s.closedCount(), Math.round(s.averageHours() * 100) / 100.0);
    }

    @Test
    void sampleDataLoadsAndSchemaCanBeAppliedTwice() {
        Database seeded = TestData.freshDatabase();
        assertTrue(seeded.isEmpty());
        seeded.loadSampleData();
        seeded.initSchema(); // IF NOT EXISTS everywhere, so this is a no-op

        assertFalse(seeded.isEmpty());
        assertEquals(14, new JdbcAssetDao(seeded).findAll().size());
        assertEquals(8, new JdbcEmployeeDao(seeded).findAll().size());
        assertEquals(4, new JdbcTicketDao(seeded).findOpen().size());
        seeded.close();
    }

    @Test
    void failedTransactionIsRolledBack() {
        assertThrows(IllegalStateException.class, () -> db.inTransaction(() -> {
            assets.save(TestData.laptop("IT-0001", "SN-1", LocalDate.of(2027, 1, 1)));
            throw new IllegalStateException("boom");
        }));
        assertTrue(assets.findByTag("IT-0001").isEmpty());
    }
}
