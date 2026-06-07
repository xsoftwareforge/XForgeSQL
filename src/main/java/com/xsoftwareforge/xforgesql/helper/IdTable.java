package com.xsoftwareforge.xforgesql.helper;

import com.xsoftwareforge.xforgesql.builder.ColumnType;
import com.xsoftwareforge.xforgesql.builder.ForeignKey;
import com.xsoftwareforge.xforgesql.builder.ForeignKeyAction;
import com.xsoftwareforge.xforgesql.builder.Key;
import com.xsoftwareforge.xforgesql.builder.KeyType;
import com.xsoftwareforge.xforgesql.builder.TableBuilder;
import com.xsoftwareforge.xforgesql.table.MySQLField;
import com.xsoftwareforge.xforgesql.table.MySQLTable;

public class IdTable extends MySQLTable {

	private MySQLField referenceField;
	
	public IdTable(String tableName, String database) {
		super(tableName, database);
	}

	public IdTable(String tableName) {
		super(tableName);
	}
	
	@Override
	public TableBuilder builder() {
		return super.builder().addField(new IdField());
	}
	
	public TableBuilder builder(MySQLField reference) {
		this.referenceField = reference;
		return super.builder().addField(new IdField()).addField(reference).addKey(new Key(reference.getFieldName() + "_key", KeyType.UNIQUE, reference.getFieldName()));
	}
	
	public TableBuilder referenceBuilder(String tableName) {		
		return referenceField != null ? new TableBuilder(tableName).addField(new IdField()).addField(referenceField)
				.addForeignKey(new ForeignKey("FK_" + getTableName() + "_" + tableName, getTableName(), ForeignKeyAction.CASCADE, ForeignKeyAction.CASCADE)
						.setReferenceColumns(referenceField.getFieldName())
						.setTargetColumns(referenceField.getFieldName())) 
				: new TableBuilder(tableName).addField(new MySQLField("id", ColumnType.INT))
				.addForeignKey(new ForeignKey("FK_" + getTableName() + "_" + tableName, getTableName(), ForeignKeyAction.CASCADE, ForeignKeyAction.CASCADE)
						.setReferenceColumns("id")
						.setTargetColumns("id"));
	}
	
}
