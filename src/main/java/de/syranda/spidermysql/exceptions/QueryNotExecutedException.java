package de.syranda.spidermysql.exceptions;

/**
 * @deprecated Migriert nach {@code com.xsoftwareforge.xforgesql} (XForgeSQL). Teil der Legacy-SpiderMySQL-API, wird in einem kuenftigen Release entfernt.
 */
@Deprecated
public class QueryNotExecutedException extends RuntimeException {

	private static final long serialVersionUID = -7113025411633801940L;
	
	public QueryNotExecutedException(String message) {
		super(message);
	}

	public QueryNotExecutedException(String message, Throwable cause) {
		super(message, cause);
	}
	
}
