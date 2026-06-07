package de.syranda.spidermysql.helper;

import de.syranda.spidermysql.builder.Key;
import de.syranda.spidermysql.builder.KeyType;

/**
 * A {@link Key} with the name "" and {@link KeyType} PRIMARY<br/>
 * <br/>
 * 
 * = {@code new Key("", KeyType.PRIMARY, String... columns)}
 * 
 * @author Boris
 *
 * @deprecated Migriert nach {@code com.xsoftwareforge.xforgesql} (XForgeSQL). Teil der Legacy-SpiderMySQL-API, wird in einem kuenftigen Release entfernt.
 */
@Deprecated
public class PrimaryKey extends Key{

	public PrimaryKey(String... columns) {
		super("", KeyType.PRIMARY, columns);
	}
	
}
