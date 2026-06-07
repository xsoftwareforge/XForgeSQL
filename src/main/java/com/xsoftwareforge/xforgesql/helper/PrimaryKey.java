package com.xsoftwareforge.xforgesql.helper;

import com.xsoftwareforge.xforgesql.builder.Key;
import com.xsoftwareforge.xforgesql.builder.KeyType;

/**
 * A {@link Key} with the name "" and {@link KeyType} PRIMARY<br/>
 * <br/>
 * 
 * = {@code new Key("", KeyType.PRIMARY, String... columns)}
 * 
 * @author Boris
 *
 */
public class PrimaryKey extends Key{

	public PrimaryKey(String... columns) {
		super("", KeyType.PRIMARY, columns);
	}
	
}
