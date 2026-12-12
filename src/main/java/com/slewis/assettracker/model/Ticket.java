package com.slewis.assettracker.model;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Objects;

/**
 * A support ticket against one asset. Status moves OPEN -> IN_PROGRESS -> CLOSED
 * (OPEN -> CLOSED is allowed for quick fixes). Closed tickets are read-only.
 */
public class Ticket {
    private static final DateTimeFormatter NOTE_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private Integer id;
    private final int assetId;
    private final int reporterId;
    private final String title;
    private final Priority priority;
    private TicketStatus status;
    private String notes;
    private String resolution;
    private final LocalDateTime openedAt;
    private LocalDateTime closedAt;

    public Ticket(Integer id, int assetId, int reporterId, String title, Priority priority, TicketStatus status,
                  String notes, String resolution, LocalDateTime openedAt, LocalDateTime closedAt) {
        this.id = id;
        this.assetId = assetId;
        this.reporterId = reporterId;
        this.title = Text.required(title, "Title");
        this.priority = Objects.requireNonNull(priority, "priority");
        this.status = Objects.requireNonNull(status, "status");
        this.notes = notes == null ? "" : notes;
        this.resolution = Text.optional(resolution);
        this.openedAt = Objects.requireNonNull(openedAt, "openedAt");
        this.closedAt = closedAt;
    }

    public static Ticket open(int assetId, int reporterId, String title, Priority priority, LocalDateTime when) {
        return new Ticket(null, assetId, reporterId, title, priority, TicketStatus.OPEN, "", null, when, null);
    }

    public Integer getId() { return id; }
    public int getAssetId() { return assetId; }
    public int getReporterId() { return reporterId; }
    public String getTitle() { return title; }
    public Priority getPriority() { return priority; }
    public TicketStatus getStatus() { return status; }
    public String getNotes() { return notes; }
    public String getResolution() { return resolution; }
    public LocalDateTime getOpenedAt() { return openedAt; }
    public LocalDateTime getClosedAt() { return closedAt; }

    public boolean isClosed() {
        return status == TicketStatus.CLOSED;
    }

    public void setId(int id) {
        if (this.id != null) {
            throw new IllegalStateException("Ticket already has id " + this.id);
        }
        this.id = id;
    }

    public void startWork() {
        if (status != TicketStatus.OPEN) {
            throw new IllegalStateException("Only OPEN tickets can be started (ticket is " + status + ").");
        }
        status = TicketStatus.IN_PROGRESS;
    }

    /** Appends a time-stamped line to the work log. */
    public void addNote(String text, LocalDateTime when) {
        requireNotClosed();
        String line = "[" + when.format(NOTE_TIME) + "] " + Text.required(text, "Note");
        notes = notes.isEmpty() ? line : notes + "\n" + line;
    }

    public void close(String resolutionNote, LocalDateTime when) {
        requireNotClosed();
        if (when.isBefore(openedAt)) {
            throw new IllegalArgumentException("Close time cannot be before the open time.");
        }
        this.resolution = Text.required(resolutionNote, "Resolution note");
        this.closedAt = when;
        this.status = TicketStatus.CLOSED;
    }

    /** How long the ticket was (or has been) open. */
    public Duration age(LocalDateTime now) {
        return Duration.between(openedAt, closedAt != null ? closedAt : now);
    }

    private void requireNotClosed() {
        if (isClosed()) {
            throw new IllegalStateException("Ticket " + id + " is already closed.");
        }
    }
}
