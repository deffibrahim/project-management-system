package com.pms.dao;

import java.sql.SQLException;

/** Distinguishes a failed database operation from an absent record. */
public final class DataAccessException extends RuntimeException {
    public DataAccessException(SQLException cause) {
        super("Database operation failed", cause);
    }
}
