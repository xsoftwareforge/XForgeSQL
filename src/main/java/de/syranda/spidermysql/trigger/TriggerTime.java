package de.syranda.spidermysql.trigger;

/**
 * @deprecated Migriert nach {@code com.xsoftwareforge.xforgesql} (XForgeSQL). Teil der Legacy-SpiderMySQL-API, wird in einem kuenftigen Release entfernt.
 */
@Deprecated
public enum TriggerTime {

	BEFORE("BEFORE"), AFTER("AFTER");
	
	private String syntax;
	
	private TriggerTime(String syntax) {
		this.syntax = syntax;	
	}
	
	public String getSyntax() {		
		return this.syntax;		
	}
	
}
