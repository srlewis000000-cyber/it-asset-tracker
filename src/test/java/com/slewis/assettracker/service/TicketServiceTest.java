package com.slewis.assettracker.service;

import com.slewis.assettracker.TestData;
import com.slewis.assettracker.TestData.MutableClock;
import com.slewis.assettracker.dao.AssetDao;
import com.slewis.assettracker.dao.EmployeeDao;
import com.slewis.assettracker.dao.jdbc.JdbcAssetDao;
import com.slewis.assettracker.dao.jdbc.JdbcEmployeeDao;
import com.slewis.assettracker.dao.jdbc.JdbcTicketDao;
import com.slewis.assettracker.db.Database;
import com.slewis.assettracker.model.Asset;
import com.slewis.assettracker.model.AssetStatus;
import com.slewis.assettracker.model.Priority;
import com.slewis.assettracker.model.Ticket;
import com.slewis.assettracker.model.TicketStatus;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.Duration;

import static com.slewis.assettracker.TestData.TODAY;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TicketServiceTest {
    private Database db;
    private MutableClock clock;
    private TicketService service;
    private int reporterId;

    @BeforeEach
    void setUp() {
        db = TestData.freshDatabase();
        clock = TestData.clockAtNineAm();
        AssetDao assets = new JdbcAssetDao(db);
        EmployeeDao employees = new JdbcEmployeeDao(db);
        service = new TicketService(new JdbcTicketDao(db), assets, employees, clock);

        assets.save(TestData.laptop("IT-0001", "SN-1", null));
        Asset retired = assets.save(TestData.laptop("IT-0009", "SN-9", null));
        retired.changeStatus(AssetStatus.RETIRED);
        assets.updateStatus(retired);
        reporterId = employees.save(TestData.employee("Jordan", "jordan@example.com")).getId();
    }

    @AfterEach
    void tearDown() {
        db.close();
    }

    private int openTicket() {
        return service.open("IT-0001", reporterId, "Battery will not charge", Priority.HIGH).getId();
    }

    @Test
    void newTicketIsOpenAndTimeStamped() {
        Ticket t = service.get(openTicket());
        assertEquals(TicketStatus.OPEN, t.getStatus());
        assertEquals(TODAY.atTime(9, 0), t.getOpenedAt());
        assertNull(t.getClosedAt());
    }

    @Test
    void cannotOpenTicketOnRetiredOrUnknownAsset() {
        assertThrows(BusinessRuleException.class, () -> service.open("IT-0009", reporterId, "x", Priority.LOW));
        assertThrows(BusinessRuleException.class, () -> service.open("IT-7777", reporterId, "x", Priority.LOW));
        assertThrows(BusinessRuleException.class, () -> service.open("IT-0001", 404, "x", Priority.LOW));
        assertThrows(BusinessRuleException.class, () -> service.open("IT-0001", reporterId, " ", Priority.LOW));
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   ", "\t"})
    void cannotCloseWithoutResolutionNote(String resolution) {
        int id = openTicket();
        BusinessRuleException e = assertThrows(BusinessRuleException.class, () -> service.close(id, resolution));
        assertTrue(e.getMessage().contains("resolution"));
        assertEquals(TicketStatus.OPEN, service.get(id).getStatus(), "ticket must stay open in the database");
    }

    @Test
    void closingRecordsResolutionAndCloseTime() {
        int id = openTicket();
        clock.advance(Duration.ofHours(5));
        service.close(id, "Replaced battery");

        Ticket t = service.get(id);
        assertEquals(TicketStatus.CLOSED, t.getStatus());
        assertEquals("Replaced battery", t.getResolution());
        assertEquals(TODAY.atTime(14, 0), t.getClosedAt());
        assertEquals(Duration.ofHours(5), t.age(TODAY.atTime(23, 0)));
        assertTrue(service.listOpen().isEmpty());
    }

    @Test
    void closedTicketsAreReadOnly() {
        int id = openTicket();
        service.close(id, "Fixed");
        assertThrows(BusinessRuleException.class, () -> service.close(id, "Fixed again"));
        assertThrows(BusinessRuleException.class, () -> service.addNote(id, "late note"));
        assertThrows(BusinessRuleException.class, () -> service.startWork(id));
    }

    @Test
    void startWorkOnlyFromOpen() {
        int id = openTicket();
        assertEquals(TicketStatus.IN_PROGRESS, service.startWork(id).getStatus());
        assertThrows(BusinessRuleException.class, () -> service.startWork(id));
    }

    @Test
    void notesAreAppendedWithTimestamps() {
        int id = openTicket();
        service.addNote(id, "Checked charger, works on another laptop");
        clock.advance(Duration.ofMinutes(90));
        service.addNote(id, "Ordered battery");

        String notes = service.get(id).getNotes();
        assertEquals("[2026-03-02 09:00] Checked charger, works on another laptop\n"
                + "[2026-03-02 10:30] Ordered battery", notes);
        assertThrows(BusinessRuleException.class, () -> service.addNote(id, ""));
    }
}
