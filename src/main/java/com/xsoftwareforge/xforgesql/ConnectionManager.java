package com.xsoftwareforge.xforgesql;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Function;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;

import com.xsoftwareforge.xforgesql.utils.ConfigValues;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

public final class ConnectionManager {

    private static HikariDataSource mainConnection;
    private static List<HikariDataSource> dataSources = new CopyOnWriteArrayList<>();
    private static SpiderExceptionHandler handler = new SpiderExceptionHandler() {      
        @Override
        public void handleException(Exception exception, boolean queryExecuted) {
        	logger.error("An error occurred while " + (queryExecuted ? "executing a query" : ""), exception);
        }               
    };
    
    private static Logger logger = LogManager.getLogger("XForgeSQL");
    
	public static Logger getLogger() {
		return logger;
	}

    private ConnectionManager() { // Verhindert Instanziierung
    }
    
    public static HikariDataSource getMainConnection() { return ConnectionManager.mainConnection; };

    public static void setExceptionHandler(SpiderExceptionHandler handler) {      
        ConnectionManager.handler = handler;      
    }

    public static void handleException(Exception exception, boolean queryExecuted) {      
        handler.handleException(exception, queryExecuted);
    }

    public static void addConnection(String host, int port, String database, String user, String password) {      
        HikariConfig config = new HikariConfig();
        config.setJdbcUrl("jdbc:mysql://" + host + ":" + port + "/" + database + "?useSSL=false");
        config.setUsername(user);
        config.setPassword(password);
        config.setMaximumPoolSize(500);
        config.setMinimumIdle(1);
        config.setConnectionTimeout(10000);
        config.setKeepaliveTime(60000);
        HikariDataSource source = new HikariDataSource(config);
        if(mainConnection == null) {
            mainConnection = source;
            ConfigValues.MYSQL_DATABASE = database;
        } else {
            dataSources.add(source);
        }
    }

    // Transaktion starten
    public static Connection startTransaction() throws SQLException {
        Connection conn = mainConnection.getConnection();
        conn.setAutoCommit(false);
        return conn;
    }

    // Transaktion bestätigen
    public static void commit(Connection conn) throws SQLException {
        if (conn != null) {
            conn.commit();
        }
    }

    // Transaktion zurücksetzen
    public static void rollback(Connection conn) {
        if (conn != null) {
            try {
                conn.rollback();
            } catch (SQLException e) {
                handleException(e, false);
            }
        }
    }
    
    /**
	 * Executes a query.
	 * Depending on the configuration the query is logged.
	 * All {@link PreparedStatement}s are closed automatically
	 * 
	 * @param query The query to execute
	 * @param writeToBackUp Whether the query should be executed on the backup connections
	 */
	public static boolean insertStatement(String query, Object... values) {		
		
		if (ConfigValues.LOG_QUERY) {
			System.out.println(query);
		}
		
		PreparedStatement ps = null;
		
		try {
			Connection conn = mainConnection.getConnection();
			ps = conn.prepareStatement(query);
			for (int i = 0; i < values.length; i++) {
				ps.setObject(i + 1, values[i].equals("null") ? null : values[i]);
			}
			ps.executeUpdate();
			ps.close();		
			conn.close();
				
			for (HikariDataSource source : dataSources) {		
				Connection backup = source.getConnection();
				ps = backup.prepareStatement(query);
				for (int i = 0; i < values.length; i++) {
					ps.setObject(i + 1, values[i].equals("null") ? null : values[i]);
				}
				ps.executeUpdate();
				ps.close();
				backup.close();
			}
						
		} catch (SQLException e) {	
			handleException(e, true);
			return false;
		} finally {		
			try {
				if (ps != null && !ps.isClosed()) {
					ps.close();
				}
			} catch (SQLException e) {
				handleException(e, true);
			}			
		}
		return true;
	}
	
	/**
	 * Executes a read query and maps the {@link ResultSet} via the given mapper.
	 * The connection, statement and result set are opened and closed within this
	 * method (try-with-resources), so callers never leak JDBC resources and no
	 * background watcher thread is required.
	 *
	 * @param query  The query to execute
	 * @param values Values for the {@link PreparedStatement}
	 * @param mapper Maps the open {@link ResultSet} to the desired result; it is
	 *               invoked while the result set is still open
	 * @return the mapped result, or {@code null} if the query failed
	 */
	public static <T> T executeQuery(String query, Object[] values, Function<ResultSet, T> mapper) {
		if (ConfigValues.LOG_QUERY) {
			System.out.println(query);
		}
		try (Connection conn = mainConnection.getConnection();
				PreparedStatement ps = conn.prepareStatement(query, ResultSet.TYPE_SCROLL_INSENSITIVE,
						ResultSet.CONCUR_READ_ONLY)) {
			for (int i = 0; i < values.length; i++) {
				ps.setObject(i + 1, values[i]);
			}
			try (ResultSet rs = ps.executeQuery()) {
				return mapper.apply(rs);
			}
		} catch (SQLException e) {
			handleException(e, true);
			return null;
		}
	}

	/**
	 * Executes a query and returns a {@link ResultSet}.
	 * Depending on the configuration the query is logged.
	 *
	 * @param query The query to execute
	 * @param values Values for {@link PreparedStatement}
	 *
	 * @return {@link ResultSet} The {@link ResultSet} of the executed query
	 * @deprecated Returns an open {@link ResultSet} whose backing connection must
	 *             be reclaimed by a polling watcher thread. Prefer
	 *             {@link #executeQuery(String, Object[], Function)}, which manages
	 *             the JDBC lifecycle itself.
	 */
	@Deprecated
	public static ResultSet resultStatement(String query, Object... values) {
		if (ConfigValues.LOG_QUERY) {
			System.out.println(query);
		}
				
		Connection conn = null;
		PreparedStatement ps = null;
		ResultSet rs = null;
		
		try {
			conn = mainConnection.getConnection();
			ps = conn.prepareStatement(query, ResultSet.TYPE_SCROLL_INSENSITIVE, ResultSet.CONCUR_READ_ONLY);
			for (int i = 0; i < values.length; i++) {
				ps.setObject(i + 1, values[i].equals("null") ? null : values[i]);
			}
			rs = ps.executeQuery();
			return rs;
			
		} catch (SQLException e) {
			handleException(e, true);
			return null;
		} finally {
			if (ps != null) {
				try {
					ps.closeOnCompletion();
				} catch (SQLException e) {
					e.printStackTrace();
				}
			}
			addToConnectionWatcherPool(conn, rs);
		}
		
	}
	
	private static ExecutorService connectionWatcherPool;
	
	/**
	 * @param connection {@link Connection} The connection the thread should close
	 * @param rs {@link ResultSet} The result set the thread should wait on to be closed
	 * @deprecated Backs the deprecated {@link #resultStatement(String, Object...)} only.
	 *             The polling watcher is no longer used by the library's own read path
	 *             (see {@link #executeQuery(String, Object[], Function)}).
	 */
	@Deprecated
	public static void addToConnectionWatcherPool(Connection connection, ResultSet rs) {
		if (connection == null || rs == null) {
			return;
		}
		if (connectionWatcherPool == null) {
			connectionWatcherPool = Executors.newCachedThreadPool(r -> {
				Thread thread = Executors.defaultThreadFactory().newThread(r);
				thread.setDaemon(true);
				return thread;
			});
		}
		connectionWatcherPool.execute(() -> {
			
			try {
				if (connection.isClosed() || rs.isClosed()) {
					return;
				}
				
				while (!rs.isClosed()) {
					Thread.sleep(10);
				}
				
				connection.close();
				
			} catch (SQLException | InterruptedException e) {
			} finally {
				if (connection != null) {
					try {
						connection.close();
					} catch (SQLException e) {
					}
				}
			}
			
		});
	}


    public static void disconnect() {
        mainConnection.close();
        dataSources.forEach(HikariDataSource::close);
        threadPool().shutdown();
    }

    private static ExecutorService service;

    public static synchronized ExecutorService threadPool() {
        if (service == null) {
            service = Executors.newCachedThreadPool();
        }
        return service;
    }
}
