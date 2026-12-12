package com.slewis.assettracker.service;

import com.slewis.assettracker.dao.AssetDao;
import com.slewis.assettracker.dao.EmployeeDao;
import com.slewis.assettracker.dao.TicketDao;
import com.slewis.assettracker.model.Asset;
import com.slewis.assettracker.model.AssetStatus;
import com.slewis.assettracker.model.Priority;
import com.slewis.assettracker.model.Ticket;
import com.slewis.assettracker.model.TicketStatus;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;

/** Rules for support tickets: who can open them, how they move through statuses, and what closing needs. */
public class TicketService {
    private static final int MAX_TITLE_LENGTH = 120;

    private final TicketDao tickets;
    private final AssetDao assets;
    private final EmployeeDao employees;
    private final Clock clock;

    public TicketService(TicketDao tickets, AssetDao assets, EmployeeDao employees, Clock clock) {
        this.tickets = tickets;
        this.assets = assets;
        this.employees = employees;
        this.clock = clock;
    }

    public Ticket open(String assetTag, int reporterId, String title, Priority priority) {
        String tag = assetTag == null ? "" : assetTag.trim().toUpperCase();
        Asset asset = assets.findByTag(tag)
                .orElseThrow(() -> new BusinessRuleException("No asset with tag '" + tag + "'."));
        if (asset.getStatus() == AssetStatus.RETIRED) {
            throw new BusinessRuleException("Cannot open a ticket on " + tag + ": the asset is retired.");
        }
        if (employees.findById(reporterId).isEmpty()) {
            throw new BusinessRuleException("No employee with id " + reporterId + ".");
        }
        if (priority == null) {
            throw new BusinessRuleException("Priority is required.");
        }
        if (title == null || title.isBlank()) {
            throw new BusinessRuleException("A ticket needs a short title.");
        }
        if (title.trim().length() > MAX_TITLE_LENGTH) {
            throw new BusinessRuleException("Title is too long (max " + MAX_TITLE_LENGTH + " characters).");
        }
        return tickets.save(Ticket.open(asset.getId(), reporterId, title.trim(), priority, now()));
    }

    public Ticket get(int id) {
        return tickets.findById(id).orElseThrow(() -> new BusinessRuleException("No ticket #" + id + "."));
    }

    public List<Ticket> listOpen() {
        return tickets.findOpen();
    }

    public List<Ticket> listForAsset(int assetId) {
        return tickets.findByAsset(assetId);
    }

    public Ticket startWork(int id) {
        Ticket ticket = get(id);
        if (ticket.getStatus() != TicketStatus.OPEN) {
            throw new BusinessRuleException("Ticket #" + id + " is " + ticket.getStatus() + ", not OPEN.");
        }
        ticket.startWork();
        tickets.update(ticket);
        return ticket;
    }

    public Ticket addNote(int id, String note) {
        Ticket ticket = requireNotClosed(id);
        if (note == null || note.isBlank()) {
            throw new BusinessRuleException("Note text is required.");
        }
        ticket.addNote(note, now());
        tickets.update(ticket);
        return ticket;
    }

    /** A ticket can only be closed with a resolution note, so the next tech knows what fixed it. */
    public Ticket close(int id, String resolution) {
        Ticket ticket = requireNotClosed(id);
        if (resolution == null || resolution.isBlank()) {
            throw new BusinessRuleException("A resolution note is required to close ticket #" + id + ".");
        }
        ticket.close(resolution, now());
        tickets.update(ticket);
        return ticket;
    }

    private Ticket requireNotClosed(int id) {
        Ticket ticket = get(id);
        if (ticket.isClosed()) {
            throw new BusinessRuleException("Ticket #" + id + " is already closed.");
        }
        return ticket;
    }

    private LocalDateTime now() {
        return LocalDateTime.now(clock).truncatedTo(ChronoUnit.SECONDS);
    }
}
