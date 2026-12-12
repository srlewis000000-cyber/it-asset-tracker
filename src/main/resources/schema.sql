-- IT Asset Tracker schema (SQLite)
-- Dates are stored as TEXT 'YYYY-MM-DD' and timestamps as 'YYYY-MM-DD HH:MM:SS',
-- so they sort correctly and work with SQLite's date()/julianday() functions.
-- Every statement is safe to run again on an existing database.

CREATE TABLE IF NOT EXISTS employee (
    employee_id  INTEGER PRIMARY KEY AUTOINCREMENT,
    first_name   TEXT    NOT NULL,
    last_name    TEXT    NOT NULL,
    email        TEXT    NOT NULL UNIQUE,
    department   TEXT    NOT NULL,
    active       INTEGER NOT NULL DEFAULT 1 CHECK (active IN (0, 1))
);

CREATE TABLE IF NOT EXISTS asset (
    asset_id       INTEGER PRIMARY KEY AUTOINCREMENT,
    asset_tag      TEXT NOT NULL UNIQUE,
    asset_type     TEXT NOT NULL CHECK (asset_type IN ('LAPTOP', 'DESKTOP', 'MONITOR', 'PHONE', 'PRINTER', 'NETWORK', 'OTHER')),
    make           TEXT NOT NULL,
    model          TEXT NOT NULL,
    serial_number  TEXT NOT NULL UNIQUE,
    status         TEXT NOT NULL DEFAULT 'IN_STOCK' CHECK (status IN ('IN_STOCK', 'ASSIGNED', 'IN_REPAIR', 'RETIRED')),
    purchase_date  TEXT NOT NULL,
    warranty_end   TEXT,
    CHECK (warranty_end IS NULL OR warranty_end >= purchase_date)
);

CREATE TABLE IF NOT EXISTS assignment (
    assignment_id   INTEGER PRIMARY KEY AUTOINCREMENT,
    asset_id        INTEGER NOT NULL REFERENCES asset (asset_id),
    employee_id     INTEGER NOT NULL REFERENCES employee (employee_id),
    checked_out_at  TEXT    NOT NULL,
    returned_at     TEXT,
    note            TEXT,
    CHECK (returned_at IS NULL OR returned_at >= checked_out_at)
);

CREATE TABLE IF NOT EXISTS ticket (
    ticket_id    INTEGER PRIMARY KEY AUTOINCREMENT,
    asset_id     INTEGER NOT NULL REFERENCES asset (asset_id),
    reporter_id  INTEGER NOT NULL REFERENCES employee (employee_id),
    title        TEXT    NOT NULL,
    priority     TEXT    NOT NULL CHECK (priority IN ('LOW', 'MEDIUM', 'HIGH', 'CRITICAL')),
    status       TEXT    NOT NULL DEFAULT 'OPEN' CHECK (status IN ('OPEN', 'IN_PROGRESS', 'CLOSED')),
    notes        TEXT    NOT NULL DEFAULT '',
    resolution   TEXT,
    opened_at    TEXT    NOT NULL,
    closed_at    TEXT,
    -- a closed ticket must have a close time and a resolution, an open one must not have a close time
    CHECK ((status = 'CLOSED' AND closed_at IS NOT NULL AND resolution IS NOT NULL)
        OR (status <> 'CLOSED' AND closed_at IS NULL))
);

-- An asset can only have one open (not yet returned) assignment at a time.
-- The service layer checks this too, but the partial unique index is the last line of defense.
CREATE UNIQUE INDEX IF NOT EXISTS ux_assignment_one_open_per_asset
    ON assignment (asset_id) WHERE returned_at IS NULL;

CREATE INDEX IF NOT EXISTS ix_asset_status        ON asset (status);
CREATE INDEX IF NOT EXISTS ix_asset_warranty_end  ON asset (warranty_end);
CREATE INDEX IF NOT EXISTS ix_assignment_employee ON assignment (employee_id);
CREATE INDEX IF NOT EXISTS ix_ticket_asset        ON ticket (asset_id);
CREATE INDEX IF NOT EXISTS ix_ticket_reporter     ON ticket (reporter_id);
CREATE INDEX IF NOT EXISTS ix_ticket_status_prio  ON ticket (status, priority);
