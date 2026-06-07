package de.syranda.spidermysql.utils;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;

import javax.xml.bind.DatatypeConverter;

import de.syranda.spidermysql.ConnectionManager;

/**
 * @deprecated Migriert nach {@code com.xsoftwareforge.xforgesql} (XForgeSQL). Teil der Legacy-SpiderMySQL-API, wird in einem kuenftigen Release entfernt.
 */
@Deprecated
public class Serializer {
	
	public static String serialize(Object obj) {

		try {
		    ByteArrayOutputStream out = new ByteArrayOutputStream();
		    ObjectOutputStream os = new ObjectOutputStream(out);		
		    os.writeObject(obj);
		    return DatatypeConverter.printHexBinary(out.toByteArray());
		} catch (IOException e) {
			ConnectionManager.handleException(e, false);;
		}

		return null;
		
	}
	
	public static Object deserialize(String hex) {
		
		try {
		    ByteArrayInputStream in = new ByteArrayInputStream(DatatypeConverter.parseHexBinary(hex));
		    ObjectInputStream is = new ObjectInputStream(in);
		    return is.readObject();
		} catch (IOException | ClassNotFoundException e) {
			ConnectionManager.handleException(e, false);;
		}
		
		return null;

	}

}
