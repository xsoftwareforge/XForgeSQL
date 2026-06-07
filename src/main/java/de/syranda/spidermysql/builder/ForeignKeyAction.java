package de.syranda.spidermysql.builder;

/**
 * Enum for foreign key actions
 * 
 * @author Boris
 *
 * @deprecated Migriert nach {@code com.xsoftwareforge.xforgesql} (XForgeSQL). Teil der Legacy-SpiderMySQL-API, wird in einem kuenftigen Release entfernt.
 */
@Deprecated
public enum ForeignKeyAction {

	NO_ACTION("NO ACTION"), CASCADE("CASCADE"), RESTRICT("RESTRICT"), SET_NULL("SET NULL");
	
	private String action;
	
	private ForeignKeyAction(String action) {	
		this.action = action;		
	}
	
	/**
	 * Gets the action
	 * 
	 * @return {@link String} The action
	 */
	public String getAction() {		
		return this.action;		
	}
	
}
