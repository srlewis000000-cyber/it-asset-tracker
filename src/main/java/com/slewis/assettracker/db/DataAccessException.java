package com.slewis.assettracker.db;

/**
 * Unchecked wrapper for SQLException so the service and UI layers don't need
 * throws clauses for every database call.
 */
public class DataAccessException extends RuntimeException {
    public DataAccessException(String message, Throwable cause) {
        super(message, cause);
    }
}
