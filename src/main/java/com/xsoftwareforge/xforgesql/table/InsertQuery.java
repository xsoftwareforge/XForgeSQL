package com.xsoftwareforge.xforgesql.table;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLRecoverableException;
import java.sql.SQLException;
import java.sql.SQLTransientException;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Queue;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

import com.xsoftwareforge.xforgesql.ConnectionManager;
import com.xsoftwareforge.xforgesql.utils.ConfigValues;

public class InsertQuery {

    static final int MYSQL_DUPLICATE_KEY_NAME_ERROR_CODE = 1061;
    static final int MAX_WRITE_ATTEMPTS = 3;
    private static final long RETRY_BACKOFF_MILLIS = 250L;
    private static final Queue<PendingWrite> PENDING_WRITES = new java.util.concurrent.ConcurrentLinkedQueue<>();
    private static final AtomicBoolean PENDING_WORKER_STARTED = new AtomicBoolean(false);
    private static ScheduledExecutorService pendingWorker;

    private String query;
    private Object[] values;
    private boolean executed = false;
    private Runnable onFailure;
    private Runnable onSuccess;

    private Boolean success;
    private volatile Integer affectedRows;
    private volatile boolean async = false;
    // true once the statement was handed to the driver; a failure after this point is
    // ambiguous (the server may have committed) and must not be retried in place.
    volatile boolean statementDispatched;
    private final StackTraceElement origin;
    private final String pluginHint;

    public InsertQuery(String query, Object... values) {
        this.query = query;
        this.values = values;
        this.origin = resolveOrigin();
        this.pluginHint = resolvePluginHint(this.origin);
    }
    
    public InsertQuery(String query) {
        this(query, new Object[0]);
    }
    
    @Deprecated
    public InsertQuery(String query, boolean writeToBackup) {
        this(query);
    }
    
    public String getQuery() {
        return query;
    }
    
    public Object[] getValues() {
            return values;
    }

    private static StackTraceElement resolveOrigin() {
        final StackTraceElement[] stack = Thread.currentThread().getStackTrace();
        for (final StackTraceElement element : stack) {
            final String className = element.getClassName();
            if (className.startsWith("com.xsoftwareforge.xforgesql.")) {
                continue;
            }
            if (className.startsWith("java.")
                    || className.startsWith("javax.")
                    || className.startsWith("sun.")
                    || className.startsWith("com.sun.")
                    || className.startsWith("com.zaxxer.hikari.")
                    || className.startsWith("org.apache.logging.")
                    || className.startsWith("org.apache.log4j.")
                    || className.startsWith("org.slf4j.")) {
                continue;
            }
            return element;
        }
        return null;
    }

    private static String resolvePluginHint(StackTraceElement origin) {
        if (origin == null) {
            return null;
        }
        final String prefix = ConfigValues.CALLER_PACKAGE_HINT_PREFIX;
        if (prefix == null || prefix.isEmpty()) {
            return null;
        }
        final String className = origin.getClassName();
        if (!className.startsWith(prefix)) {
            return null;
        }
        final String remainder = className.substring(prefix.length());
        final int dot = remainder.indexOf('.');
        if (dot <= 0) {
            return null;
        }
        return remainder.substring(0, dot);
    }

    private void logQueryContext() {
        final String originText = origin != null ? origin.toString() : null;
        if (pluginHint != null && originText != null) {
            ConnectionManager.getLogger().error(
                    "Query context: pluginHint={}, origin={}, query={}",
                    pluginHint,
                    originText,
                    query);
            return;
        }
        if (originText != null) {
            ConnectionManager.getLogger().error("Query context: origin={}, query={}", originText, query);
            return;
        }
        ConnectionManager.getLogger().error("Query context: query={}", query);
    }
    
    public void sync() {
    	 // Normale Ausführung ohne Transaktion
    	try {
			executeWithRetry(false);
		} catch (SQLException e) {
            if (shouldQueueAfterFailure(e)) {
                enqueuePendingWrite(e);
            }
			handleException(e);
		}
    }
    
    public void transSync() {
    	// Ausführung innerhalb einer Transaktion
    	try {
			executeWithRetry(true);
		} catch (SQLException e) {
			handleException(e);
		}
    }
    
    public void async() {
        executed = true;
        async = true;
        ConnectionManager.threadPool().execute(() -> {
            sync();
        });
    }
    
    private void execute(boolean transaction) throws SQLException {
        Connection conn = null;
        try {
            if (transaction) {
                conn = ConnectionManager.getMainConnection().getConnection();
                conn.setAutoCommit(false); // Transaktion starten
            }
            syncOperation(conn);
            if (transaction && conn != null) {
                conn.commit(); // Commit, wenn alles erfolgreich ist
            }
        } catch (SQLException e) {
            if (transaction && conn != null) {
                conn.rollback(); // Rollback im Fehlerfall
            }
            throw e; // Re-throw the exception to be handled outside
        } finally {
            if (transaction && conn != null) {
                conn.close(); // Schließen der Verbindung, wenn sie hier geöffnet wurde
            }
        }
    }

    private void executeWithRetry(boolean transaction) throws SQLException {
        SQLException lastException = null;
        final int attempts = transaction ? 1 : MAX_WRITE_ATTEMPTS;
        for (int attempt = 1; attempt <= attempts; attempt++) {
            statementDispatched = false;
            try {
                execute(transaction);
                return;
            } catch (SQLException e) {
                lastException = e;
                if (!shouldRetryInPlace(e, statementDispatched) || attempt >= attempts) {
                    throw e;
                }
                sleepBeforeRetry(attempt);
            }
        }
        throw lastException;
    }

    private static void sleepBeforeRetry(int attempt) {
        try {
            Thread.sleep(RETRY_BACKOFF_MILLIS * attempt);
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
        }
    }

    
    void syncOperation(Connection conn) throws SQLException {
        Connection usedConn = conn != null ? conn : ConnectionManager.getMainConnection().getConnection();
        try {
            statementDispatched = true;
            this.affectedRows = executeStatement(usedConn, query, values);
            this.success = true;
            if (onSuccess != null) {
                onSuccess.run();
            }
        } catch (SQLException e) {
            if (shouldIgnoreSQLException(e)) {
                this.success = true;
                if (onSuccess != null) {
                    onSuccess.run();
                }
                return;
            }
            this.success = false;
            throw e;
        } finally {
            if (conn == null && usedConn != null) {
                usedConn.close();
            }
        }
    }

    private static int executeStatement(Connection connection, String query, Object[] values) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(query)) {
            for (int i = 0; i < values.length; i++) {
                ps.setObject(i + 1, values[i]);
            }
            return ps.executeUpdate();
        }
    }
    
    public static void runTransaction(List<InsertQuery> queries) {
        Connection conn = null;
		try {
			conn = ConnectionManager.getMainConnection().getConnection();
		} catch (SQLException e) {
			ConnectionManager.handleException(e, true);
			return;
		}
		if(conn == null) {
			ConnectionManager.getLogger().error("Connection is null, aborting transaction.");
			return;
		}
        try {
            conn.setAutoCommit(false);
            for (InsertQuery query : queries) {
                query.syncOperation(conn);
            }
            conn.commit();
        } catch (SQLException e) {
            try {
				conn.rollback();
			} catch (SQLException e1) {
				ConnectionManager.handleException(e1, true);
			}
        } finally {
            try {
				conn.close();
			} catch (SQLException e) {
				ConnectionManager.handleException(e, true);
			}
        }
    }
    
	public static void runTransaction(InsertQuery... queries) throws SQLException {
        runTransaction(List.of(queries));
	}

    boolean shouldIgnoreSQLException(SQLException exception) {
        if (exception == null || query == null) {
            return false;
        }
        if (exception.getErrorCode() != MYSQL_DUPLICATE_KEY_NAME_ERROR_CODE) {
            return false;
        }
        final String normalizedQuery = query.trim().toUpperCase();
        return normalizedQuery.startsWith("CREATE INDEX ") || normalizedQuery.startsWith("CREATE UNIQUE INDEX ");
    }

    boolean shouldQueueAfterFailure(SQLException exception) {
        return isTransientConnectionFailure(exception) && isReplayableWriteQuery(query);
    }

    /**
     * An in-place retry is only safe while the statement never reached the server —
     * i.e. connection acquisition failed. Once dispatched, a transient failure is
     * ambiguous (MySQL may have committed and only the ACK was lost); retrying then
     * could apply a non-idempotent write twice.
     */
    static boolean shouldRetryInPlace(SQLException exception, boolean statementDispatched) {
        return !statementDispatched && isTransientConnectionFailure(exception);
    }

    static boolean isTransientConnectionFailure(SQLException exception) {
        if (exception == null) {
            return false;
        }
        if (exception instanceof SQLTransientException || exception instanceof SQLRecoverableException) {
            return true;
        }
        final String state = exception.getSQLState();
        return state != null && state.startsWith("08");
    }

    static boolean isReplayableWriteQuery(String query) {
        if (query == null) {
            return false;
        }
        final String normalized = query.trim().toUpperCase(Locale.ROOT);
        if (normalized.startsWith("INSERT IGNORE ")) {
            return true;
        }
        if (normalized.startsWith("INSERT ") && normalized.contains(" ON DUPLICATE KEY UPDATE ")) {
            return true;
        }
        return normalized.startsWith("UPDATE ") || normalized.startsWith("DELETE ");
    }

    private void enqueuePendingWrite(SQLException cause) {
        PENDING_WRITES.add(new PendingWrite(query, Arrays.copyOf(values, values.length), pluginHint,
                origin != null ? origin.toString() : null));
        startPendingWorker();
        ConnectionManager.getLogger().warn(
                "Queued transient SpiderSQL write for retry after database recovery. pendingWrites={}, pluginHint={}, cause={}",
                PENDING_WRITES.size(),
                pluginHint,
                cause.getMessage());
    }

    private static void startPendingWorker() {
        if (!PENDING_WORKER_STARTED.compareAndSet(false, true)) {
            return;
        }
        pendingWorker = Executors.newSingleThreadScheduledExecutor(r -> {
            final Thread thread = new Thread(r, "xforgesql-pending-write-retry");
            thread.setDaemon(true);
            return thread;
        });
        pendingWorker.scheduleWithFixedDelay(InsertQuery::flushPendingWrites, 1L, 5L, TimeUnit.SECONDS);
    }

    static void flushPendingWrites() {
        final int initialSize = PENDING_WRITES.size();
        for (int i = 0; i < initialSize; i++) {
            final PendingWrite pending = PENDING_WRITES.poll();
            if (pending == null) {
                return;
            }
            try (Connection connection = ConnectionManager.getMainConnection().getConnection()) {
                executeStatement(connection, pending.query, pending.values);
                ConnectionManager.getLogger().info(
                        "Replayed queued SpiderSQL write. pendingWrites={}, pluginHint={}, origin={}",
                        PENDING_WRITES.size(),
                        pending.pluginHint,
                        pending.origin);
            } catch (SQLException e) {
                if (isTransientConnectionFailure(e)) {
                    PENDING_WRITES.add(pending);
                    return;
                }
                ConnectionManager.getLogger().error(
                        "Dropping queued SpiderSQL write after non-transient replay failure. pluginHint={}, origin={}, query={}",
                        pending.pluginHint,
                        pending.origin,
                        pending.query,
                        e);
            }
        }
    }
    
    private void handleException(SQLException e) {
        if (onFailure != null) {
            onFailure.run();
        }
        logQueryContext();
        ConnectionManager.handleException(e, true);
    }
    
    public InsertQuery onFailure(Runnable onFailure) {
        this.onFailure = onFailure;
        return this;
    }
    
    public InsertQuery onSuccess(Runnable onSuccess) {
        this.onSuccess = onSuccess;
        return this;
    }
    
    public Boolean isSuccess() {
        return success;
    }
    
    public boolean isExecuted() {
        return executed;
    }

    /**
     * The number of rows the statement changed, or {@code null} when that number is
     * unknown: the query never ran, it failed, it was queued for a later retry, or it
     * was dispatched via {@link #async()}.
     *
     * <p>A guard such as {@code WHERE balance >= ?} reports {@code 0} when it rejected
     * the write. {@code null} must never be read as a rejection — the outcome is open.
     *
     * <p>A non-null count is exact: it comes from exactly one dispatch of the statement.
     * Automatic in-place retries only happen when the statement never reached the server
     * (connection acquisition failed); writes replayed from the pending queue report
     * {@code null}.
     */
    public Integer getAffectedRows() {
        return async ? null : affectedRows;
    }

    private static final class PendingWrite {
        private final String query;
        private final Object[] values;
        private final String pluginHint;
        private final String origin;

        private PendingWrite(String query, Object[] values, String pluginHint, String origin) {
            this.query = query;
            this.values = values;
            this.pluginHint = pluginHint;
            this.origin = origin;
        }
    }
}
