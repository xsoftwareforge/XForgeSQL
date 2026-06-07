package de.syranda.spidermysql.table;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.sql.SQLTransientConnectionException;
import java.sql.SQLException;

import org.junit.jupiter.api.Test;

class InsertQueryTest {

    @Test
    void shouldIgnoreSQLExceptionForDuplicateIndexNameOnCreateIndex() {
        final InsertQuery query = new InsertQuery(
                "CREATE UNIQUE INDEX uniq_player_transport_event ON player_transport_ledger (event_key)");

        final SQLException exception = new SQLException(
                "Duplicate key name 'uniq_player_transport_event'",
                "42000",
                InsertQuery.MYSQL_DUPLICATE_KEY_NAME_ERROR_CODE);

        assertTrue(query.shouldIgnoreSQLException(exception));
    }

    @Test
    void shouldNotIgnoreSQLExceptionForDuplicateKeyNameOnOtherQueries() {
        final InsertQuery query = new InsertQuery(
                "INSERT INTO player_transport_ledger (event_key) VALUES (?)",
                "event");

        final SQLException exception = new SQLException(
                "Duplicate key name 'uniq_player_transport_event'",
                "42000",
                InsertQuery.MYSQL_DUPLICATE_KEY_NAME_ERROR_CODE);

        assertFalse(query.shouldIgnoreSQLException(exception));
    }

    @Test
    void detectsTransientConnectionFailuresAsRetryable() {
        final SQLException exception = new SQLTransientConnectionException("Connection is not available");

        assertTrue(InsertQuery.isTransientConnectionFailure(exception));
    }

    @Test
    void queuesOnlyReplayableWriteQueriesAfterTransientFailure() {
        final SQLException exception = new SQLTransientConnectionException("Connection is not available");

        assertTrue(new InsertQuery(
                "INSERT INTO blueprints (blueprint_id) VALUES (?) ON DUPLICATE KEY UPDATE blueprint_id=?",
                "bp-1",
                "bp-1")
                .shouldQueueAfterFailure(exception));
        assertTrue(new InsertQuery("UPDATE blueprints SET name=? WHERE blueprint_id=?", "Name", "bp-1")
                .shouldQueueAfterFailure(exception));
        assertFalse(new InsertQuery("INSERT INTO audit_log (message) VALUES (?)", "created")
                .shouldQueueAfterFailure(exception));
        assertFalse(new InsertQuery("SELECT * FROM blueprints")
                .shouldQueueAfterFailure(exception));
    }
}
