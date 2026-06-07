package de.syranda.spidermysql.table;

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

import de.syranda.spidermysql.ConnectionManager;

/**
 * @deprecated Migriert nach {@code com.xsoftwareforge.xforgesql} (XForgeSQL). Teil der Legacy-SpiderMySQL-API, wird in einem kuenftigen Release entfernt.
 */
@Deprecated
public class InsertQuery {

    private static final String PLUGIN_PACKAGE_PREFIX = "com.spacewar.";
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
            if (className.startsWith("de.syranda.spidermysql.")) {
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
        final String className = origin.getClassName();
        if (!className.startsWith(PLUGIN_PACKAGE_PREFIX)) {
            return null;
        }
        final String remainder = className.substring(PLUGIN_PACKAGE_PREFIX.length());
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
            try {
                execute(transaction);
                return;
            } catch (SQLException e) {
                lastException = e;
                if (!isTransientConnectionFailure(e) || attempt >= attempts) {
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

    
    private void syncOperation(Connection conn) throws SQLException {
        Connection usedConn = conn != null ? conn : ConnectionManager.getMainConnection().getConnection();
        try {
            executeStatement(usedConn, query, values);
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

    private static void executeStatement(Connection connection, String query, Object[] values) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(query)) {
            for (int i = 0; i < values.length; i++) {
                ps.setObject(i + 1, values[i]);
            }
            ps.executeUpdate();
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
    
//    private void syncOperation(Connection conn) throws SQLException {
//        Connection usedConn = conn != null ? conn : ConnectionManager.getMainConnection().getConnection();
//        System.out.println(String.format("syncOperation aufgerufen mit Connection: %s", (usedConn != null ? usedConn.toString() : "null")));
//
//        try (PreparedStatement ps = usedConn.prepareStatement(query)) {
//            System.out.println(String.format("| %-20s | %-130s |", "Parameter Nr.", "Wert"));
//            for (int i = 0; i < values.length; i++) {
//                ps.setObject(i + 1, values[i]);
//                System.out.println(String.format("| %-20d | %-130s |", i + 1, values[i]));
//            }
//            
//            String debugQuery = query;
//            for (int i = 0; i < values.length; i++) {
//                Object value = values[i];
//                String valueString = (value instanceof String) ? "'" + value + "'" : value.toString();
//                debugQuery = debugQuery.replaceFirst("\\?", valueString);
//            }
//            System.out.println("Debug Query: " + debugQuery);
//            
//            int rowsAffected = ps.executeUpdate();
//            System.out.println(String.format("| %-20s | %-130s |", "Zeilen aktualisiert", rowsAffected + " Zeile(n) aktualisiert."));
//            this.success = true;
//            if (onSuccess != null) {
//                onSuccess.run();
//            }
//        } catch (SQLException e) {
//            this.success = false;
//            System.out.println(String.format("| %-20s | %-130s |", "SQLException", e.getMessage()));
//            throw e;
//        } finally {
//            if (conn == null && usedConn != null) {
//                usedConn.close();
//                System.out.println(String.format("| %-20s | %-130s |", "Verbindung", "geschlossen."));
//            }
//        }
//        System.out.println("============================================================================================================================");
//    }
//
//    public static void runTransaction(List<InsertQuery> queries) {
//        Connection conn = null;
//        try {
//            conn = ConnectionManager.getMainConnection().getConnection();
//        } catch (SQLException e) {
//            ConnectionManager.handleException(e, true);
//            System.out.println(String.format("| %-20s | %-130s |", "Fehler", "beim Abrufen der Verbindung: " + e.getMessage()));
//            return;
//        }
//        if (conn == null) {
//            ConnectionManager.getLogger().error("Connection is null, aborting transaction.");
//            return;
//        }
//        try {
//            conn.setAutoCommit(false);
//            System.out.println(String.format("| %-20s | %-130s |", "Transaktion", "gestartet."));
//            for (InsertQuery query : queries) {
//                query.syncOperation(conn);
//            }
//            conn.commit();
//            System.out.println(String.format("| %-20s | %-130s |", "Transaktion", "erfolgreich, Commit durchgeführt."));
//        } catch (SQLException e) {
//            try {
//                conn.rollback();
//                System.out.println(String.format("| %-20s | %-130s |", "Rollback", "durchgeführt nach Fehler."));
//            } catch (SQLException e1) {
//                ConnectionManager.handleException(e1, true);
//                System.out.println(String.format("| %-20s | %-130s |", "Fehler", "beim Rollback: " + e1.getMessage()));
//            }
//        } finally {
//            try {
//                conn.close();
//                System.out.println(String.format("| %-20s | %-130s |", "Verbindung", "geschlossen."));
//            } catch (SQLException e) {
//                ConnectionManager.handleException(e, true);
//                System.out.println(String.format("| %-20s | %-130s |", "Fehler", "beim Schließen der Verbindung: " + e.getMessage()));
//            }
//        }
//        System.out.println("============================================================================================================================");
//    }
//
//    public static void runTransaction(InsertQuery... queries) throws SQLException {
//        runTransaction(List.of(queries));
//    }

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
            final Thread thread = new Thread(r, "spidersql-pending-write-retry");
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
