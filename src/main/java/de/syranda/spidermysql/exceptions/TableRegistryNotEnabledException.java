package de.syranda.spidermysql.exceptions;

/**
 * @deprecated Migriert nach {@code com.xsoftwareforge.xforgesql} (XForgeSQL). Teil der Legacy-SpiderMySQL-API, wird in einem kuenftigen Release entfernt.
 */
@Deprecated
public class TableRegistryNotEnabledException extends RuntimeException {

	private static final long serialVersionUID = 2590445833861925666L;

	public TableRegistryNotEnabledException(String message) {
		super(message);
	}
	
}
