package com.slewis.assettracker.dao.jdbc;

import com.slewis.assettracker.dao.TicketDao;
import com.slewis.assettracker.db.Database;
import com.slewis.assettracker.db.SqlTime;
import com.slewis.assettracker.model.CloseTimeStat;
import com.slewis.assettracker.model.Priority;
import com.slewis.assettracker.model.Ticket;
import com.slewis.assettracker.model.TicketStatus;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public class JdbcTicketDao implements TicketDao {
    private static final String COLUMNS =
            "ticket_id, asset_id, reporter_id, title, priority, status, notes, resolution, opened_at, closed_at";
    private static final String URGENCY_ORDER =
            "CASE priority WHEN 'CRITICAL' THEN 0 WHEN 'HIGH' THEN 1 WHEN 'MEDIUM' THEN 2 ELSE 3 END";

    private static final String INSERT = "INSERT INTO ticket (asset_id, reporter_id, title, priority, status, notes, "
            + "resolution, opened_at, closed_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)";
    private static final String UPDATE =
            "UPDATE ticket SET status = ?, notes = ?, resolution = ?, closed_at = ? WHERE ticket_id = ?";
    private static final String BY_ID = "SELECT " + COLUMNS + " FROM ticket WHERE ticket_id = ?";
    private static final String OPEN = "SELECT " + COLUMNS + " FROM ticket WHERE status <> 'CLOSED' "
            + "ORDER BY " + URGENCY_ORDER + ", opened_at";
    private static final String BY_ASSET =
            "SELECT " + COLUMNS + " FROM ticket WHERE asset_id = ? ORDER BY opened_at DESC";
    private static final String COUNT_OPEN_BY_PRIORITY =
            "SELECT priority, COUNT(*) FROM ticket WHERE status <> 'CLOSED' GROUP BY priority";
    // julianday() returns fractional days, so the difference * 24 is hours
    private static final String AVG_CLOSE_HOURS = "SELECT priority, COUNT(*), "
            + "AVG((julianday(closed_at) - julianday(opened_at)) * 24.0) "
            + "FROM ticket WHERE status = 'CLOSED' GROUP BY priority";

    private final JdbcHelper jdbc;

    public JdbcTicketDao(Database database) {
        this.jdbc = new JdbcHelper(database);
    }

    @Override
    public Ticket save(Ticket t) {
        int id = jdbc.insert(INSERT, t.getAssetId(), t.getReporterId(), t.getTitle(), t.getPriority(), t.getStatus(),
                t.getNotes(), t.getResolution(), t.getOpenedAt(), t.getClosedAt());
        t.setId(id);
        return t;
    }

    @Override
    public void update(Ticket t) {
        jdbc.update(UPDATE, t.getStatus(), t.getNotes(), t.getResolution(), t.getClosedAt(), t.getId());
    }

    @Override
    public Optional<Ticket> findById(int id) {
        return jdbc.queryOne(BY_ID, JdbcTicketDao::map, id);
    }

    @Override
    public List<Ticket> findOpen() {
        return jdbc.query(OPEN, JdbcTicketDao::map);
    }

    @Override
    public List<Ticket> findByAsset(int assetId) {
        return jdbc.query(BY_ASSET, JdbcTicketDao::map, assetId);
    }

    @Override
    public Map<Priority, Integer> countOpenByPriority() {
        Map<Priority, Integer> counts = new EnumMap<>(Priority.class);
        for (Priority p : Priority.values()) {
            counts.put(p, 0);
        }
        jdbc.query(COUNT_OPEN_BY_PRIORITY, rs -> counts.put(Priority.valueOf(rs.getString(1)), rs.getInt(2)));
        return counts;
    }

    @Override
    public List<CloseTimeStat> averageCloseTimeByPriority() {
        List<CloseTimeStat> stats = jdbc.query(AVG_CLOSE_HOURS, rs -> new CloseTimeStat(
                Priority.valueOf(rs.getString(1)), rs.getInt(2), rs.getDouble(3)));
        stats.sort(Comparator.comparing(CloseTimeStat::priority).reversed());
        return stats;
    }

    private static Ticket map(ResultSet rs) throws SQLException {
        return new Ticket(
                rs.getInt("ticket_id"),
                rs.getInt("asset_id"),
                rs.getInt("reporter_id"),
                rs.getString("title"),
                Priority.valueOf(rs.getString("priority")),
                TicketStatus.valueOf(rs.getString("status")),
                rs.getString("notes"),
                rs.getString("resolution"),
                SqlTime.parseTimestamp(rs.getString("opened_at")),
                SqlTime.parseTimestamp(rs.getString("closed_at")));
    }
}
