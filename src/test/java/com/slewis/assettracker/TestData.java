package com.slewis.assettracker;

import com.slewis.assettracker.db.Database;
import com.slewis.assettracker.model.Asset;
import com.slewis.assettracker.model.AssetType;
import com.slewis.assettracker.model.Employee;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;

/** Shared setup for tests: a fresh in-memory database, a fixed "today", and small factories. */
public final class TestData {
    public static final LocalDate TODAY = LocalDate.of(2026, 3, 2);

    private TestData() {
    }

    public static Database freshDatabase() {
        Database db = Database.inMemory();
        db.initSchema();
        return db;
    }

    public static MutableClock clockAtNineAm() {
        return new MutableClock(TODAY.atTime(9, 0).toInstant(ZoneOffset.UTC));
    }

    public static Asset laptop(String tag, String serial, LocalDate warrantyEnd) {
        return new Asset(tag, AssetType.LAPTOP, "Contoso", "ProBook 14", serial, TODAY.minusYears(2), warrantyEnd);
    }

    public static Employee employee(String firstName, String email) {
        return new Employee(firstName, "Tester", email, "Finance");
    }

    /** A clock that tests can move forward, e.g. to close a ticket a few hours after it was opened. */
    public static final class MutableClock extends Clock {
        private Instant now;

        public MutableClock(Instant start) {
            this.now = start;
        }

        public void advance(Duration amount) {
            now = now.plus(amount);
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    }
}
