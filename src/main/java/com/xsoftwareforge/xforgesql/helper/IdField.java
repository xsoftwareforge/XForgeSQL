package com.xsoftwareforge.xforgesql.helper;

import com.xsoftwareforge.xforgesql.builder.ColumnType;
import com.xsoftwareforge.xforgesql.table.MySQLField;

/**
 * A {@link MySQLField} with the field name "id" and an auto incremention and primary key flag<br/>
 * <br/>
 * = {@code new MySQLField("id", ColumnType.INT).setAutoIncrement(true).setPrimaryKey(true);}
 * 
 * @author Boris
 *
 */
public class IdField extends MySQLField {

	public IdField() {
		super("id", ColumnType.INT);
		
		setAutoIncrement(true);
		setPrimaryKey(true);
		
	}
	
}
