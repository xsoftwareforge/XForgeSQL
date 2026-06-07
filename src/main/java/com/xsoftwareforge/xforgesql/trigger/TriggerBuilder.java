package com.xsoftwareforge.xforgesql.trigger;

import com.xsoftwareforge.xforgesql.ConnectionManager;
import com.xsoftwareforge.xforgesql.syntax.MySQLTableSyntax;

public class TriggerBuilder {

	private String name;
	private String table;
	
	private TriggerTime triggerTime;
	private TriggerEvent triggerEvent;
	
	private String forEachRow;
	
	public TriggerBuilder(String name, String table, TriggerTime triggerTime, TriggerEvent triggerEvent) {
		this.name = name;
		this.table = table;
		this.triggerTime = triggerTime;
		this.triggerEvent = triggerEvent;
		forEachRow = "";
	}
	
	public TriggerBuilder(String name) {
		this.name = name;
		forEachRow = "";		
	}
	
	public TriggerBuilder addStatement(String statement) {		
		forEachRow += statement + ";";
		return this;				
	}
	
	public TriggerBuilder setTriggerTime(TriggerTime triggerTime) {		
		this.triggerTime = triggerTime;
		return this;		
	}
	
	public TriggerBuilder setTriggerEvent(TriggerEvent triggerEvent) {		
		this.triggerEvent = triggerEvent;
		return this;		
	}
	
	public TriggerBuilder setTable(String table) {		
		this.table = table;
		return this;		
	}
	
	public void build() {
		new Trigger(name).delete();
		ConnectionManager.insertStatement(buildQuery());
	}

	/**
	 * Builds the {@code CREATE TRIGGER} statement without executing it. The trigger
	 * and table names are backtick-quoted via
	 * {@link MySQLTableSyntax#quoteIdentifier(String)}.
	 *
	 * @return the {@code CREATE TRIGGER} statement
	 */
	String buildQuery() {
		return "CREATE TRIGGER " + MySQLTableSyntax.quoteIdentifier(name) + " " + triggerTime.getSyntax() + " "
				+ triggerEvent.getSyntax() + " ON " + MySQLTableSyntax.quoteIdentifier(table) + " FOR EACH ROW BEGIN "
				+ forEachRow + " END;";
	}
	
}
