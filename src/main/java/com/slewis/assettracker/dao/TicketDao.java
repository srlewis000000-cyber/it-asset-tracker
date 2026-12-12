package com.slewis.assettracker.dao;

import com.slewis.assettracker.model.CloseTimeStat;
import com.slewis.assettracker.model.Priority;
import com.slewis.assettracker.model.Ticket;

import java.util.List;
import java.util.Map;
import java.util.Optional;

public interface TicketDao {
    Ticket save(Ticket ticket);

    /** Saves status, notes, resolution and closed time. */
    void update(Ticket ticket);

    Optional<Ticket> findById(int id);

    /** Tickets that are not closed, most urgent first, then oldest first. */
    List<Ticket> findOpen();

    List<Ticket> findByAsset(int assetId);

    Map<Priority, Integer> countOpenByPriority();

    /** One row per priority that has at least one closed ticket. */
    List<CloseTimeStat> averageCloseTimeByPriority();
}
