package com.slewis.assettracker.service;

import com.slewis.assettracker.dao.AssetDao;
import com.slewis.assettracker.dao.AssignmentDao;
import com.slewis.assettracker.dao.EmployeeDao;
import com.slewis.assettracker.db.Database;
import com.slewis.assettracker.model.Asset;
import com.slewis.assettracker.model.AssetStatus;
import com.slewis.assettracker.model.AssetType;
import com.slewis.assettracker.model.Assignment;
import com.slewis.assettracker.model.Employee;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.regex.Pattern;

/** Rules for the equipment lifecycle: adding, checking out, returning, repair and retirement. */
public class AssetService {
    /** Department tag format, e.g. IT-1001 or NET-0042. */
    private static final Pattern TAG_FORMAT = Pattern.compile("[A-Z]{2,5}-\\d{4}");
    public static final int MAX_WARRANTY_WINDOW_DAYS = 365;

    private final Database database;
    private final AssetDao assets;
    private final EmployeeDao employees;
    private final AssignmentDao assignments;
    private final Clock clock;

    public AssetService(Database database, AssetDao assets, EmployeeDao employees, AssignmentDao assignments,
                        Clock clock) {
        this.database = database;
        this.assets = assets;
        this.employees = employees;
        this.assignments = assignments;
        this.clock = clock;
    }

    public Asset addAsset(String tag, AssetType type, String make, String model, String serialNumber,
                          LocalDate purchaseDate, LocalDate warrantyEnd) {
        String cleanTag = tag == null ? "" : tag.trim().toUpperCase();
        if (!TAG_FORMAT.matcher(cleanTag).matches()) {
            throw new BusinessRuleException("Asset tag must look like IT-1234 (2-5 letters, dash, 4 digits).");
        }
        if (assets.findByTag(cleanTag).isPresent()) {
            throw new BusinessRuleException("Asset tag " + cleanTag + " is already in use.");
        }
        if (serialNumber != null && assets.serialExists(serialNumber.trim())) {
            throw new BusinessRuleException("Serial number " + serialNumber.trim() + " is already on file.");
        }
        if (type == null || purchaseDate == null) {
            throw new BusinessRuleException("Asset type and purchase date are required.");
        }
        if (purchaseDate.isAfter(today())) {
            throw new BusinessRuleException("Purchase date cannot be in the future.");
        }
        if (warrantyEnd != null && warrantyEnd.isBefore(purchaseDate)) {
            throw new BusinessRuleException("Warranty end cannot be before the purchase date.");
        }
        return assets.save(new Asset(cleanTag, type, make, model, serialNumber, purchaseDate, warrantyEnd));
    }

    public Asset getByTag(String tag) {
        String cleanTag = tag == null ? "" : tag.trim().toUpperCase();
        return assets.findByTag(cleanTag)
                .orElseThrow(() -> new BusinessRuleException("No asset with tag '" + cleanTag + "'."));
    }

    public Asset getById(int id) {
        return assets.findById(id).orElseThrow(() -> new BusinessRuleException("No asset with id " + id + "."));
    }

    public List<Asset> listAll() {
        return assets.findAll();
    }

    public List<Asset> listByStatus(AssetStatus status) {
        return assets.findByStatus(status);
    }

    /** Checks an asset out to an employee. The asset row and the assignment row change together or not at all. */
    public Assignment checkOut(String tag, int employeeId, String note) {
        Asset asset = getByTag(tag);
        switch (asset.getStatus()) {
            case RETIRED -> throw new BusinessRuleException(
                    "Cannot assign " + asset.getTag() + ": the asset is retired.");
            case IN_REPAIR -> throw new BusinessRuleException(
                    "Cannot assign " + asset.getTag() + ": the asset is in repair.");
            case ASSIGNED -> throw new BusinessRuleException(
                    asset.getTag() + " is already assigned. Return it before assigning it again.");
            default -> { }
        }
        Employee employee = employees.findById(employeeId)
                .orElseThrow(() -> new BusinessRuleException("No employee with id " + employeeId + "."));
        if (!employee.isActive()) {
            throw new BusinessRuleException(employee.getFullName() + " is inactive and cannot receive equipment.");
        }
        return database.inTransaction(() -> {
            asset.changeStatus(AssetStatus.ASSIGNED);
            assets.updateStatus(asset);
            return assignments.save(Assignment.checkOut(asset.getId(), employeeId, now(), note));
        });
    }

    /** Ends the open assignment and puts the asset back in stock. */
    public Assignment checkIn(String tag) {
        Asset asset = getByTag(tag);
        Assignment open = assignments.findOpenByAsset(asset.getId())
                .orElseThrow(() -> new BusinessRuleException(asset.getTag() + " is not checked out."));
        return database.inTransaction(() -> {
            open.markReturned(now());
            assignments.markReturned(open);
            asset.changeStatus(AssetStatus.IN_STOCK);
            assets.updateStatus(asset);
            return open;
        });
    }

    public void sendToRepair(String tag) {
        Asset asset = getByTag(tag);
        if (asset.getStatus() != AssetStatus.IN_STOCK) {
            throw new BusinessRuleException("Only in-stock assets can go to repair (" + asset.getTag() + " is "
                    + asset.getStatus() + "). Return it first if it is assigned.");
        }
        asset.changeStatus(AssetStatus.IN_REPAIR);
        assets.updateStatus(asset);
    }

    public void returnFromRepair(String tag) {
        Asset asset = getByTag(tag);
        if (asset.getStatus() != AssetStatus.IN_REPAIR) {
            throw new BusinessRuleException(asset.getTag() + " is not in repair.");
        }
        asset.changeStatus(AssetStatus.IN_STOCK);
        assets.updateStatus(asset);
    }

    public void retire(String tag) {
        Asset asset = getByTag(tag);
        if (asset.getStatus() == AssetStatus.RETIRED) {
            throw new BusinessRuleException(asset.getTag() + " is already retired.");
        }
        if (asset.getStatus() == AssetStatus.ASSIGNED) {
            throw new BusinessRuleException("Cannot retire " + asset.getTag() + " while it is assigned. Return it first.");
        }
        asset.changeStatus(AssetStatus.RETIRED);
        assets.updateStatus(asset);
    }

    /** Active (non-retired) assets whose warranty ends between today and today + days. */
    public List<Asset> warrantiesExpiringWithin(int days) {
        if (days < 1 || days > MAX_WARRANTY_WINDOW_DAYS) {
            throw new BusinessRuleException("Days must be between 1 and " + MAX_WARRANTY_WINDOW_DAYS + ".");
        }
        LocalDate today = today();
        return assets.findWarrantyEndingBetween(today, today.plusDays(days));
    }

    public List<Assignment> currentAssignments() {
        return assignments.findOpen();
    }

    public List<Assignment> history(String tag) {
        return assignments.findByAsset(getByTag(tag).getId());
    }

    public LocalDate today() {
        return LocalDate.now(clock);
    }

    private LocalDateTime now() {
        return LocalDateTime.now(clock).truncatedTo(ChronoUnit.SECONDS);
    }
}
