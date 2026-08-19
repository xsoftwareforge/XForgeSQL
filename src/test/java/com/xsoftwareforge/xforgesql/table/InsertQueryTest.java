package com.xsoftwareforge.xforgesql.table;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.SQLTransientConnectionException;

import org.junit.jupiter.api.Test;

class InsertQueryTest {

    /**
     * A JDBC connection whose {@code executeUpdate} returns {@code updateCount}, or throws
     * {@code failure} when one is given. Everything else returns a type-appropriate default.
     */
    private static Connection fakeConnection(int updateCount, SQLException failure) {
        PreparedStatement statement = (PreparedStatement) Proxy.newProxyInstance(
                InsertQueryTest.class.getClassLoader(), new Class<?>[] { PreparedStatement.class },
                (proxy, method, args) -> {
                    if ("executeUpdate".equals(method.getName())) {
                        if (failure != null) {
                            throw failure;
                        }
                        return updateCount;
                    }
                    return defaultValue(method.getReturnType());
                });
        return (Connection) Proxy.newProxyInstance(
                InsertQueryTest.class.getClassLoader(), new Class<?>[] { Connection.class },
                (proxy, method, args) -> "prepareStatement".equals(method.getName())
                        ? statement
                        : defaultValue(method.getReturnType()));
    }

    private static Object defaultValue(Class<?> type) {
        if (type == boolean.class) {
            return false;
        }
        if (type == int.class) {
            return 0;
        }
        if (type == long.class) {
            return 0L;
        }
        return null;
    }

    @Test
    void reportsAffectedRowCountAfterExecution() throws SQLException {
        InsertQuery query = new InsertQuery("UPDATE wallets SET points=? WHERE id=?", 5, 7);
        query.syncOperation(fakeConnection(3, null));
        assertEquals(3, query.getAffectedRows());
    }

    @Test
    void reportsZeroWhenAGuardMatchedNoRow() throws SQLException {
        InsertQuery query = new InsertQuery("UPDATE wallets SET points=points-? WHERE points>=?", 5, 5);
        query.syncOperation(fakeConnection(0, null));
        assertEquals(0, query.getAffectedRows());
    }

    @Test
    void unexecutedQueryReportsAbsentNotZero() {
        assertNull(new InsertQuery("UPDATE wallets SET points=? WHERE id=?", 5, 7).getAffectedRows());
    }

    @Test
    void failedExecutionReportsAbsent() {
        InsertQuery query = new InsertQuery("UPDATE wallets SET points=? WHERE id=?", 5, 7);
        SQLException failure = new SQLTransientConnectionException("Connection is not available");
        assertThrows(SQLException.class, () -> query.syncOperation(fakeConnection(0, failure)));
        assertNull(query.getAffectedRows());
        // The same failure is what queues the write for a later retry, so a queued write is
        // absent too — it must never be read as "the guard rejected it".
        assertTrue(query.shouldQueueAfterFailure(failure));
    }

    @Test
    void asyncExecutionReportsAbsent() {
        InsertQuery query = new InsertQuery("UPDATE wallets SET points=? WHERE id=?", 5, 7);
        query.async();
        assertNull(query.getAffectedRows());
    }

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
    void retriesInPlaceOnlyBeforeTheStatementWasDispatched() {
        SQLException transientFailure = new SQLTransientConnectionException("Connection is not available");
        // Pre-dispatch (connection acquisition failed): safe to retry.
        assertTrue(InsertQuery.shouldRetryInPlace(transientFailure, false));
        // Post-dispatch: the server may have committed — never retry in place.
        assertFalse(InsertQuery.shouldRetryInPlace(transientFailure, true));
        assertFalse(InsertQuery.shouldRetryInPlace(new SQLException("syntax error", "42000", 1064), false));
    }

    @Test
    void syncOperationMarksTheStatementAsDispatched() throws SQLException {
        InsertQuery query = new InsertQuery("UPDATE wallets SET points=? WHERE id=?", 5, 7);
        assertFalse(query.statementDispatched);
        query.syncOperation(fakeConnection(1, null));
        assertTrue(query.statementDispatched);

        // Also set when executeUpdate itself fails — that failure is post-dispatch.
        InsertQuery failing = new InsertQuery("UPDATE wallets SET points=? WHERE id=?", 5, 7);
        SQLException failure = new SQLTransientConnectionException("Connection is not available");
        assertThrows(SQLException.class, () -> failing.syncOperation(fakeConnection(0, failure)));
        assertTrue(failing.statementDispatched);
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
