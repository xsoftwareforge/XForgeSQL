package de.syranda.spidermysql.utils;

/**
 * @deprecated Migriert nach {@code com.xsoftwareforge.xforgesql} (XForgeSQL). Teil der Legacy-SpiderMySQL-API, wird in einem kuenftigen Release entfernt.
 */
@Deprecated
public class Utils {

	public static String replaceLastSemicolon(String str) {
	    if (str != null && str.length() > 0 && str.charAt(str.length() - 1) == ';') {
	        str = str.substring(0, str.length() - 1);
	    }
	    return str;
	}

}
