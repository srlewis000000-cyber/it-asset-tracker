package com.slewis.assettracker.service;

import com.slewis.assettracker.TestData;
import com.slewis.assettracker.dao.AssetDao;
import com.slewis.assettracker.dao.AssignmentDao;
import com.slewis.assettracker.dao.EmployeeDao;
import com.slewis.assettracker.dao.jdbc.JdbcAssetDao;
import com.slewis.assettracker.dao.jdbc.JdbcAssignmentDao;
import com.slewis.assettracker.dao.jdbc.JdbcEmployeeDao;
import com.slewis.assettracker.db.Database;
import com.slewis.assettracker.model.Asset;
import com.slewis.assettracker.model.AssetStatus;
import com.slewis.assettracker.model.AssetType;
import com.slewis.assettracker.model.Assignment;
import com.slewis.assettracker.model.Employee;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static com.slewis.assettracker.TestData.TODAY;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AssetServiceTest {
    private Database db;
    private AssetDao assetDao;
    private EmployeeDao employeeDao;
    private AssignmentDao assignmentDao;
    private AssetService service;
    private EmployeeService employeeService;
    private Employee avery;

    @BeforeEach
    void setUp() {
        db = TestData.freshDatabase();
        assetDao = new JdbcAssetDao(db);
        employeeDao = new JdbcEmployeeDao(db);
        assignmentDao = new JdbcAssignmentDao(db);
        service = new AssetService(db, assetDao, employeeDao, assignmentDao, TestData.clockAtNineAm());
        employeeService = new EmployeeService(employeeDao, assignmentDao);
        avery = employeeDao.save(TestData.employee("Avery", "avery@example.com"));
    }

    @AfterEach
    void tearDown() {
        db.close();
    }

    private Asset addLaptop(String tag, LocalDate warrantyEnd) {
        return service.addAsset(tag, AssetType.LAPTOP, "Contoso", "ProBook 14", "SN-" + tag,
                TODAY.minusYears(1), warrantyEnd);
    }

    @Test
    void addAssetNormalizesTheTag() {
        Asset asset = service.addAsset("  it-2001 ", AssetType.MONITOR, "Fabrikam", "ViewLine 27", "FBK-1",
                TODAY, null);
        assertEquals("IT-2001", asset.getTag());
        assertEquals(AssetStatus.IN_STOCK, service.getByTag("it-2001").getStatus());
    }

    @Test
    void addAssetRejectsBadInput() {
        addLaptop("IT-0001", null);
        assertThrows(BusinessRuleException.class, () -> addLaptop("LAPTOP1", null), "bad tag format");
        assertThrows(BusinessRuleException.class, () -> addLaptop("IT-0001", null), "duplicate tag");
        assertThrows(BusinessRuleException.class, () -> service.addAsset("IT-0002", AssetType.LAPTOP, "Contoso",
                "ProBook 14", "SN-IT-0001", TODAY, null), "duplicate serial");
        assertThrows(BusinessRuleException.class, () -> service.addAsset("IT-0003", AssetType.LAPTOP, "Contoso",
                "ProBook 14", "SN-3", TODAY.plusDays(1), null), "purchase date in the future");
        assertThrows(BusinessRuleException.class, () -> service.addAsset("IT-0004", AssetType.LAPTOP, "Contoso",
                "ProBook 14", "SN-4", TODAY, TODAY.minusDays(1)), "warranty before purchase");
        assertEquals(1, service.listAll().size());
    }

    @Test
    void checkOutMarksAssetAssignedAndRecordsWhoHasIt() {
        addLaptop("IT-0001", null);
        Assignment a = service.checkOut("it-0001", avery.getId(), "new hire");

        assertEquals(AssetStatus.ASSIGNED, service.getByTag("IT-0001").getStatus());
        assertEquals(avery.getId(), a.getEmployeeId());
        assertEquals(TODAY.atTime(9, 0), a.getCheckedOutAt());
        assertEquals(1, service.currentAssignments().size());
    }

    @Test
    void cannotAssignRetiredAsset() {
        addLaptop("IT-0001", null);
        service.retire("IT-0001");

        BusinessRuleException e = assertThrows(BusinessRuleException.class,
                () -> service.checkOut("IT-0001", avery.getId(), null));
        assertTrue(e.getMessage().contains("retired"));
        assertTrue(service.currentAssignments().isEmpty());
    }

    @Test
    void cannotAssignAssetThatIsInRepairOrAlreadyOut() {
        addLaptop("IT-0001", null);
        addLaptop("IT-0002", null);
        service.sendToRepair("IT-0001");
        service.checkOut("IT-0002", avery.getId(), null);

        assertThrows(BusinessRuleException.class, () -> service.checkOut("IT-0001", avery.getId(), null));
        assertThrows(BusinessRuleException.class, () -> service.checkOut("IT-0002", avery.getId(), null));
    }

    @Test
    void cannotAssignToInactiveOrUnknownEmployee() {
        addLaptop("IT-0001", null);
        employeeService.deactivate(avery.getId());

        assertThrows(BusinessRuleException.class, () -> service.checkOut("IT-0001", avery.getId(), null));
        assertThrows(BusinessRuleException.class, () -> service.checkOut("IT-0001", 404, null));
        assertEquals(AssetStatus.IN_STOCK, service.getByTag("IT-0001").getStatus());
    }

    @Test
    void checkInPutsAssetBackInStock() {
        addLaptop("IT-0001", null);
        service.checkOut("IT-0001", avery.getId(), null);
        Assignment returned = service.checkIn("IT-0001");

        assertFalse(returned.isOpen());
        assertEquals(AssetStatus.IN_STOCK, service.getByTag("IT-0001").getStatus());
        assertEquals(1, service.history("IT-0001").size());
        assertThrows(BusinessRuleException.class, () -> service.checkIn("IT-0001"), "not checked out any more");
    }

    @Test
    void cannotRetireAssignedAssetOrRetireTwice() {
        addLaptop("IT-0001", null);
        service.checkOut("IT-0001", avery.getId(), null);
        assertThrows(BusinessRuleException.class, () -> service.retire("IT-0001"));

        service.checkIn("IT-0001");
        service.retire("IT-0001");
        assertThrows(BusinessRuleException.class, () -> service.retire("IT-0001"));
        assertThrows(BusinessRuleException.class, () -> service.sendToRepair("IT-0001"));
    }

    @Test
    void employeeWithEquipmentCannotBeDeactivated() {
        addLaptop("IT-0001", null);
        service.checkOut("IT-0001", avery.getId(), null);
        assertThrows(BusinessRuleException.class, () -> employeeService.deactivate(avery.getId()));

        service.checkIn("IT-0001");
        employeeService.deactivate(avery.getId());
        assertFalse(employeeService.get(avery.getId()).isActive());
    }

    @Test
    void duplicateEmployeeEmailIsRejectedIgnoringCase() {
        assertThrows(BusinessRuleException.class,
                () -> employeeService.add("Other", "Person", "AVERY@example.com", "Sales"));
        assertThrows(IllegalArgumentException.class,
                () -> employeeService.add("Bad", "Email", "not-an-email", "Sales"));
    }

    @Test
    void warrantyReportCoversTodayThroughThirtyDaysAndSkipsRetired() {
        addLaptop("IT-0001", TODAY.plusDays(30));   // last day in the window
        addLaptop("IT-0002", TODAY.plusDays(31));   // just outside
        addLaptop("IT-0003", TODAY.minusDays(1));   // already expired
        addLaptop("IT-0004", TODAY.plusDays(3));
        addLaptop("IT-0005", TODAY.plusDays(10));
        addLaptop("IT-0006", null);                 // no warranty on file
        service.retire("IT-0005");

        List<String> tags = service.warrantiesExpiringWithin(30).stream().map(Asset::getTag).toList();
        assertEquals(List.of("IT-0004", "IT-0001"), tags);
    }

    @Test
    void warrantyWindowMustBeReasonable() {
        assertThrows(BusinessRuleException.class, () -> service.warrantiesExpiringWithin(0));
        assertThrows(BusinessRuleException.class, () -> service.warrantiesExpiringWithin(366));
    }
}
