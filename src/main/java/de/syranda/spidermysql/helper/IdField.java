package de.syranda.spidermysql.helper;

import de.syranda.spidermysql.builder.ColumnType;
import de.syranda.spidermysql.table.MySQLField;

/**
 * A {@link MySQLField} with the field name "id" and an auto incremention and primary key flag<br/>
 * <br/>
 * = {@code new MySQLField("id", ColumnType.INT).setAutoIncrement(true).setPrimaryKey(true);}
 * 
 * @author Boris
 *
 * @deprecated Migriert nach {@code com.xsoftwareforge.xforgesql} (XForgeSQL). Teil der Legacy-SpiderMySQL-API, wird in einem kuenftigen Release entfernt.
 */
@Deprecated
public class IdField extends MySQLField {

	public IdField() {
		super("id", ColumnType.INT);
		
		setAutoIncrement(true);
		setPrimaryKey(true);
		
	}
	
}
