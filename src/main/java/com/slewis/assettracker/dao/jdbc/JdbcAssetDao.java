package com.slewis.assettracker.dao.jdbc;

import com.slewis.assettracker.dao.AssetDao;
import com.slewis.assettracker.db.Database;
import com.slewis.assettracker.db.SqlTime;
import com.slewis.assettracker.model.Asset;
import com.slewis.assettracker.model.AssetStatus;
import com.slewis.assettracker.model.AssetType;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public class JdbcAssetDao implements AssetDao {
    private static final String COLUMNS =
            "asset_id, asset_tag, asset_type, make, model, serial_number, status, purchase_date, warranty_end";

    private static final String INSERT =
            "INSERT INTO asset (asset_tag, asset_type, make, model, serial_number, status, purchase_date, warranty_end) "
                    + "VALUES (?, ?, ?, ?, ?, ?, ?, ?)";
    private static final String UPDATE_STATUS = "UPDATE asset SET status = ? WHERE asset_id = ?";
    private static final String BY_ID = "SELECT " + COLUMNS + " FROM asset WHERE asset_id = ?";
    private static final String BY_TAG = "SELECT " + COLUMNS + " FROM asset WHERE asset_tag = ?";
    private static final String SERIAL_COUNT = "SELECT COUNT(*) FROM asset WHERE serial_number = ?";
    private static final String ALL = "SELECT " + COLUMNS + " FROM asset ORDER BY asset_tag";
    private static final String BY_STATUS = "SELECT " + COLUMNS + " FROM asset WHERE status = ? ORDER BY asset_tag";
    private static final String WARRANTY_BETWEEN = "SELECT " + COLUMNS + " FROM asset "
            + "WHERE warranty_end BETWEEN ? AND ? AND status <> 'RETIRED' ORDER BY warranty_end, asset_tag";
    private static final String COUNT_BY_STATUS = "SELECT status, COUNT(*) FROM asset GROUP BY status";

    private final JdbcHelper jdbc;

    public JdbcAssetDao(Database database) {
        this.jdbc = new JdbcHelper(database);
    }

    @Override
    public Asset save(Asset a) {
        int id = jdbc.insert(INSERT, a.getTag(), a.getType(), a.getMake(), a.getModel(), a.getSerialNumber(),
                a.getStatus(), a.getPurchaseDate(), a.getWarrantyEnd());
        a.setId(id);
        return a;
    }

    @Override
    public void updateStatus(Asset asset) {
        jdbc.update(UPDATE_STATUS, asset.getStatus(), asset.getId());
    }

    @Override
    public Optional<Asset> findById(int id) {
        return jdbc.queryOne(BY_ID, JdbcAssetDao::map, id);
    }

    @Override
    public Optional<Asset> findByTag(String tag) {
        return jdbc.queryOne(BY_TAG, JdbcAssetDao::map, tag);
    }

    @Override
    public boolean serialExists(String serialNumber) {
        return jdbc.queryInt(SERIAL_COUNT, serialNumber) > 0;
    }

    @Override
    public List<Asset> findAll() {
        return jdbc.query(ALL, JdbcAssetDao::map);
    }

    @Override
    public List<Asset> findByStatus(AssetStatus status) {
        return jdbc.query(BY_STATUS, JdbcAssetDao::map, status);
    }

    @Override
    public List<Asset> findWarrantyEndingBetween(LocalDate from, LocalDate to) {
        return jdbc.query(WARRANTY_BETWEEN, JdbcAssetDao::map, from, to);
    }

    @Override
    public Map<AssetStatus, Integer> countByStatus() {
        Map<AssetStatus, Integer> counts = new EnumMap<>(AssetStatus.class);
        for (AssetStatus s : AssetStatus.values()) {
            counts.put(s, 0); // statuses with no rows still show up as 0
        }
        jdbc.query(COUNT_BY_STATUS, rs -> counts.put(AssetStatus.valueOf(rs.getString(1)), rs.getInt(2)));
        return counts;
    }

    private static Asset map(ResultSet rs) throws SQLException {
        return new Asset(
                rs.getInt("asset_id"),
                rs.getString("asset_tag"),
                AssetType.valueOf(rs.getString("asset_type")),
                rs.getString("make"),
                rs.getString("model"),
                rs.getString("serial_number"),
                AssetStatus.valueOf(rs.getString("status")),
                SqlTime.parseDate(rs.getString("purchase_date")),
                SqlTime.parseDate(rs.getString("warranty_end")));
    }
}
