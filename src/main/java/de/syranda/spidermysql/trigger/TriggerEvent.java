package de.syranda.spidermysql.trigger;

/**
 * @deprecated Migriert nach {@code com.xsoftwareforge.xforgesql} (XForgeSQL). Teil der Legacy-SpiderMySQL-API, wird in einem kuenftigen Release entfernt.
 */
@Deprecated
public enum TriggerEvent {

	
	INSERT("INSERT"), DELETE("DELETE"), UPDATE("UPDATE");
	
	private String syntax;
	
	private TriggerEvent(String syntax) {
		this.syntax = syntax;
	}
	
	public String getSyntax() {		
		return this.syntax;		
	}
	
}
