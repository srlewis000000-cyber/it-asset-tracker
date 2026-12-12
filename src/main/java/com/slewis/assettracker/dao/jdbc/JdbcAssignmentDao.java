package com.slewis.assettracker.dao.jdbc;

import com.slewis.assettracker.dao.AssignmentDao;
import com.slewis.assettracker.db.Database;
import com.slewis.assettracker.db.SqlTime;
import com.slewis.assettracker.model.Assignment;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

public class JdbcAssignmentDao implements AssignmentDao {
    private static final String COLUMNS = "assignment_id, asset_id, employee_id, checked_out_at, returned_at, note";

    private static final String INSERT =
            "INSERT INTO assignment (asset_id, employee_id, checked_out_at, returned_at, note) VALUES (?, ?, ?, ?, ?)";
    private static final String MARK_RETURNED =
            "UPDATE assignment SET returned_at = ? WHERE assignment_id = ? AND returned_at IS NULL";
    private static final String OPEN_BY_ASSET =
            "SELECT " + COLUMNS + " FROM assignment WHERE asset_id = ? AND returned_at IS NULL";
    private static final String ALL_OPEN =
            "SELECT " + COLUMNS + " FROM assignment WHERE returned_at IS NULL ORDER BY checked_out_at";
    private static final String BY_ASSET =
            "SELECT " + COLUMNS + " FROM assignment WHERE asset_id = ? ORDER BY checked_out_at DESC";
    private static final String COUNT_OPEN_BY_EMPLOYEE =
            "SELECT COUNT(*) FROM assignment WHERE employee_id = ? AND returned_at IS NULL";

    private final JdbcHelper jdbc;

    public JdbcAssignmentDao(Database database) {
        this.jdbc = new JdbcHelper(database);
    }

    @Override
    public Assignment save(Assignment a) {
        int id = jdbc.insert(INSERT, a.getAssetId(), a.getEmployeeId(), a.getCheckedOutAt(), a.getReturnedAt(),
                a.getNote());
        a.setId(id);
        return a;
    }

    @Override
    public void markReturned(Assignment assignment) {
        int changed = jdbc.update(MARK_RETURNED, assignment.getReturnedAt(), assignment.getId());
        if (changed != 1) {
            throw new IllegalStateException("Assignment " + assignment.getId() + " was not open.");
        }
    }

    @Override
    public Optional<Assignment> findOpenByAsset(int assetId) {
        return jdbc.queryOne(OPEN_BY_ASSET, JdbcAssignmentDao::map, assetId);
    }

    @Override
    public List<Assignment> findOpen() {
        return jdbc.query(ALL_OPEN, JdbcAssignmentDao::map);
    }

    @Override
    public List<Assignment> findByAsset(int assetId) {
        return jdbc.query(BY_ASSET, JdbcAssignmentDao::map, assetId);
    }

    @Override
    public int countOpenByEmployee(int employeeId) {
        return jdbc.queryInt(COUNT_OPEN_BY_EMPLOYEE, employeeId);
    }

    private static Assignment map(ResultSet rs) throws SQLException {
        return new Assignment(
                rs.getInt("assignment_id"),
                rs.getInt("asset_id"),
                rs.getInt("employee_id"),
                SqlTime.parseTimestamp(rs.getString("checked_out_at")),
                SqlTime.parseTimestamp(rs.getString("returned_at")),
                rs.getString("note"));
    }
}
