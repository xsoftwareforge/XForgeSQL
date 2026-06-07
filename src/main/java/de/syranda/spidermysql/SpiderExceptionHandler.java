package de.syranda.spidermysql;

/**
 * ExceptionHandler for exceptions thrown by the API
 * 
 * @author Boris
 *
 * @deprecated Migriert nach {@code com.xsoftwareforge.xforgesql} (XForgeSQL). Teil der Legacy-SpiderMySQL-API, wird in einem kuenftigen Release entfernt.
 */
@Deprecated
public interface SpiderExceptionHandler {
	
	/**
	 * Handles the thrown exception
	 * 
	 * @param exception The exception which has been thrown
	 * @param queryExecuted Whether the query has been executed
	 */
	public void handleException(Exception exception, boolean queryExecuted);

}
