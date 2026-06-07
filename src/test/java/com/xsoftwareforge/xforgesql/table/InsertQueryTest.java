package com.xsoftwareforge.xforgesql.table;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.sql.SQLException;
import java.sql.SQLTransientConnectionException;

import org.junit.jupiter.api.Test;

class InsertQueryTest {

    @Test
    void ignoresDuplicateIndexNameOnCreateIndex() {
        InsertQuery query = new InsertQuery(
                "CREATE UNIQUE INDEX uniq_event ON ledger (event_key)");
        SQLException exception = new SQLException(
                "Duplicate key name 'uniq_event'", "42000", InsertQuery.MYSQL_DUPLICATE_KEY_NAME_ERROR_CODE);
        assertTrue(query.shouldIgnoreSQLException(exception));
    }

    @Test
    void doesNotIgnoreDuplicateKeyOnNonIndexQueries() {
        InsertQuery query = new InsertQuery("INSERT INTO ledger (event_key) VALUES (?)", "event");
        SQLException exception = new SQLException(
                "Duplicate key name 'uniq_event'", "42000", InsertQuery.MYSQL_DUPLICATE_KEY_NAME_ERROR_CODE);
        assertFalse(query.shouldIgnoreSQLException(exception));
    }

    @Test
    void detectsTransientConnectionFailures() {
        assertTrue(InsertQuery.isTransientConnectionFailure(
                new SQLTransientConnectionException("Connection is not available")));
        assertFalse(InsertQuery.isTransientConnectionFailure(new SQLException("syntax error", "42000", 1064)));
    }

    @Test
    void queuesOnlyReplayableWriteQueriesAfterTransientFailure() {
        SQLException transientFailure = new SQLTransientConnectionException("Connection is not available");
        assertTrue(new InsertQuery(
                "INSERT INTO blueprints (id) VALUES (?) ON DUPLICATE KEY UPDATE id=?", "bp-1", "bp-1")
                .shouldQueueAfterFailure(transientFailure));
        assertTrue(new InsertQuery("UPDATE blueprints SET name=? WHERE id=?", "Name", "bp-1")
                .shouldQueueAfterFailure(transientFailure));
        assertFalse(new InsertQuery("INSERT INTO audit_log (message) VALUES (?)", "created")
                .shouldQueueAfterFailure(transientFailure));
        assertFalse(new InsertQuery("SELECT * FROM blueprints").shouldQueueAfterFailure(transientFailure));
    }
}
