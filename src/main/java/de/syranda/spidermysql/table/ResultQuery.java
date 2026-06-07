package de.syranda.spidermysql.table;

import java.sql.ResultSet;
import java.util.Arrays;
import java.util.function.Consumer;
import java.util.stream.Collectors;

import de.syranda.spidermysql.ConnectionManager;
import de.syranda.spidermysql.exceptions.QueryNotExecutedException;

/**
 * @deprecated Migriert nach {@code com.xsoftwareforge.xforgesql} (XForgeSQL). Teil der Legacy-SpiderMySQL-API, wird in einem kuenftigen Release entfernt.
 */
@Deprecated
public class ResultQuery {

	private String query;
	private Object[] values;
	
	private Runnable onFailure;
	private Runnable onSuccess;
	
	private Boolean success = false;
	private boolean debug = false;
	
	public ResultQuery(String query) {
		this(query, new Object[0]);
	}
		
	public ResultQuery(String query, Object... values) {
		this.query = query;		
		this.values = values;
	}
	
	public String getQuery() {
		return query;
	}
	
	public RecordResult sync() {
		 String result = Arrays.stream(values)
                 .map(Object::toString) // Wandelt jedes Objekt in einen String um
                 .collect(Collectors.joining(", ")); // Fügt alle Strings zusammen, getrennt durch Komma
			if (debug) {
				System.out.println("Executing query: " + query + " with values: " + result);
			}
		ResultSet rs = ConnectionManager.resultStatement(query, values);
		this.success = rs != null;
		
		if (this.success) {
		    if (onSuccess != null) {
			    onSuccess.run();
		    }
		} else {
		    if (onFailure != null) {
		    	onFailure.run();
		    }
		    throw new QueryNotExecutedException("Query did not return a ResultSet: " + query);
		}   
		
		return new RecordResult(rs);
	}
	
	public void async(Consumer<RecordResult> consumer) {
		ConnectionManager.threadPool().execute(() -> consumer.accept(sync()));
	}
	
	public ResultQuery onFailure(Runnable onFailure) {
		this.onFailure = onFailure;
		return this;
	}
	
	public ResultQuery onSuccess(Runnable onSuccess) {
		this.onSuccess = onSuccess;
		return this;
	}
	
	public Boolean isSuccess() {
		return success;
	}

}
