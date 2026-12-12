package com.slewis.assettracker.db;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.function.Supplier;
import java.util.stream.Collectors;

/**
 * Owns the single JDBC connection the app uses. A console app has one user at a time,
 * so one connection is enough, and it lets tests use an in-memory database
 * (every new connection to ":memory:" would be a different, empty database).
 */
public final class Database implements AutoCloseable {
    private final Connection connection;

    private Database(Connection connection) {
        this.connection = connection;
    }

    public static Database open(String jdbcUrl) {
        try {
            Connection connection = DriverManager.getConnection(jdbcUrl);
            try (Statement st = connection.createStatement()) {
                // SQLite ignores REFERENCES clauses unless this is turned on for each connection
                st.execute("PRAGMA foreign_keys = ON");
            }
            return new Database(connection);
        } catch (SQLException e) {
            throw new DataAccessException("Could not open database " + jdbcUrl, e);
        }
    }

    public static Database openFile(Path file) {
        return open("jdbc:sqlite:" + file.toAbsolutePath());
    }

    public static Database inMemory() {
        return open("jdbc:sqlite::memory:");
    }

    public Connection connection() {
        return connection;
    }

    /** Creates tables and indexes if they don't exist yet. */
    public void initSchema() {
        runScript("/schema.sql");
    }

    public void loadSampleData() {
        runScript("/seed.sql");
    }

    public boolean isEmpty() {
        try (Statement st = connection.createStatement();
             ResultSet rs = st.executeQuery("SELECT COUNT(*) FROM asset")) {
            return rs.next() && rs.getInt(1) == 0;
        } catch (SQLException e) {
            throw new DataAccessException("Could not count assets", e);
        }
    }

    /**
     * Runs the work inside one transaction: commit if it returns normally, roll back if it throws.
     * Nested calls just join the outer transaction.
     */
    public <T> T inTransaction(Supplier<T> work) {
        try {
            if (!connection.getAutoCommit()) {
                return work.get();
            }
            connection.setAutoCommit(false);
            try {
                T result = work.get();
                connection.commit();
                return result;
            } catch (RuntimeException e) {
                connection.rollback();
                throw e;
            } finally {
                connection.setAutoCommit(true);
            }
        } catch (SQLException e) {
            throw new DataAccessException("Transaction failed", e);
        }
    }

    public void runInTransaction(Runnable work) {
        inTransaction(() -> {
            work.run();
            return null;
        });
    }

    /**
     * Executes a bundled .sql file. These scripts are fixed files inside the jar (no user input),
     * so a plain Statement is fine here. Full-line "--" comments are skipped and statements are
     * split on semicolons, which is enough for our own scripts.
     */
    private void runScript(String resource) {
        String sql;
        try (InputStream in = Database.class.getResourceAsStream(resource)) {
            if (in == null) {
                throw new IllegalStateException("Missing resource " + resource);
            }
            sql = new String(in.readAllBytes(), StandardCharsets.UTF_8).lines()
                    .filter(line -> !line.trim().startsWith("--"))
                    .collect(Collectors.joining("\n"));
        } catch (IOException e) {
            throw new IllegalStateException("Could not read " + resource, e);
        }
        runInTransaction(() -> {
            try (Statement st = connection.createStatement()) {
                for (String statement : sql.split(";")) {
                    if (!statement.isBlank()) {
                        st.execute(statement);
                    }
                }
            } catch (SQLException e) {
                throw new DataAccessException("Failed running " + resource, e);
            }
        });
    }

    @Override
    public void close() {
        try {
            connection.close();
        } catch (SQLException e) {
            throw new DataAccessException("Could not close database", e);
        }
    }
}
