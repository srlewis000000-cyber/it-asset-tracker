package com.slewis.assettracker.model;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Objects;

/**
 * A tracked piece of equipment. Identity fields (tag, serial, dates) are fixed once created;
 * only the status changes, and only through {@link #changeStatus(AssetStatus)}.
 */
public class Asset {
    private Integer id;
    private final String tag;
    private final AssetType type;
    private final String make;
    private final String model;
    private final String serialNumber;
    private AssetStatus status;
    private final LocalDate purchaseDate;
    private final LocalDate warrantyEnd; // null = no warranty on file

    /** Constructor for a brand new asset that has not been saved yet. */
    public Asset(String tag, AssetType type, String make, String model, String serialNumber,
                 LocalDate purchaseDate, LocalDate warrantyEnd) {
        this(null, tag, type, make, model, serialNumber, AssetStatus.IN_STOCK, purchaseDate, warrantyEnd);
    }

    /** Full constructor, used when loading a row from the database. */
    public Asset(Integer id, String tag, AssetType type, String make, String model, String serialNumber,
                 AssetStatus status, LocalDate purchaseDate, LocalDate warrantyEnd) {
        this.id = id;
        this.tag = Text.required(tag, "Asset tag");
        this.type = Objects.requireNonNull(type, "type");
        this.make = Text.required(make, "Make");
        this.model = Text.required(model, "Model");
        this.serialNumber = Text.required(serialNumber, "Serial number");
        this.status = Objects.requireNonNull(status, "status");
        this.purchaseDate = Objects.requireNonNull(purchaseDate, "purchaseDate");
        if (warrantyEnd != null && warrantyEnd.isBefore(purchaseDate)) {
            throw new IllegalArgumentException("Warranty end cannot be before the purchase date.");
        }
        this.warrantyEnd = warrantyEnd;
    }

    public Integer getId() { return id; }
    public String getTag() { return tag; }
    public AssetType getType() { return type; }
    public String getMake() { return make; }
    public String getModel() { return model; }
    public String getSerialNumber() { return serialNumber; }
    public AssetStatus getStatus() { return status; }
    public LocalDate getPurchaseDate() { return purchaseDate; }
    public LocalDate getWarrantyEnd() { return warrantyEnd; }

    public String getDescription() {
        return make + " " + model;
    }

    /** Called by the DAO once the database has assigned a key. */
    public void setId(int id) {
        if (this.id != null) {
            throw new IllegalStateException("Asset " + tag + " already has id " + this.id);
        }
        this.id = id;
    }

    public void changeStatus(AssetStatus newStatus) {
        if (status == AssetStatus.RETIRED) {
            throw new IllegalStateException("Asset " + tag + " is retired and cannot change status.");
        }
        this.status = Objects.requireNonNull(newStatus, "newStatus");
    }

    /** Days until the warranty ends (negative if it already ended), or null if there is no warranty. */
    public Long warrantyDaysLeft(LocalDate today) {
        return warrantyEnd == null ? null : ChronoUnit.DAYS.between(today, warrantyEnd);
    }

    @Override
    public String toString() {
        return tag + " " + type + " " + getDescription() + " [" + status + "]";
    }
}
