package com.slewis.assettracker.model;

import java.time.LocalDateTime;
import java.util.Objects;

/** One check-out of an asset to an employee. returnedAt stays null while the asset is still out. */
public class Assignment {
    private Integer id;
    private final int assetId;
    private final int employeeId;
    private final LocalDateTime checkedOutAt;
    private LocalDateTime returnedAt;
    private final String note;

    public Assignment(Integer id, int assetId, int employeeId, LocalDateTime checkedOutAt,
                      LocalDateTime returnedAt, String note) {
        this.id = id;
        this.assetId = assetId;
        this.employeeId = employeeId;
        this.checkedOutAt = Objects.requireNonNull(checkedOutAt, "checkedOutAt");
        this.returnedAt = returnedAt;
        this.note = Text.optional(note);
    }

    public static Assignment checkOut(int assetId, int employeeId, LocalDateTime when, String note) {
        return new Assignment(null, assetId, employeeId, when, null, note);
    }

    public Integer getId() { return id; }
    public int getAssetId() { return assetId; }
    public int getEmployeeId() { return employeeId; }
    public LocalDateTime getCheckedOutAt() { return checkedOutAt; }
    public LocalDateTime getReturnedAt() { return returnedAt; }
    public String getNote() { return note; }

    public boolean isOpen() {
        return returnedAt == null;
    }

    public void setId(int id) {
        if (this.id != null) {
            throw new IllegalStateException("Assignment already has id " + this.id);
        }
        this.id = id;
    }

    public void markReturned(LocalDateTime when) {
        if (!isOpen()) {
            throw new IllegalStateException("Assignment " + id + " was already returned.");
        }
        if (when.isBefore(checkedOutAt)) {
            throw new IllegalArgumentException("Return time cannot be before the check-out time.");
        }
        this.returnedAt = when;
    }
}
