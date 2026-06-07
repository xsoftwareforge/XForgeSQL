package de.syranda.spidermysql.provider;

/**
 * @deprecated Migriert nach {@code com.xsoftwareforge.xforgesql} (XForgeSQL). Teil der Legacy-SpiderMySQL-API, wird in einem kuenftigen Release entfernt.
 */
@Deprecated
public interface ProvidedClass {

	public default MySQLObjectProvider<?> provider() {
		return MySQLObjectProvider.forClass(getClass());
	}
	
	public default void save() {
		provider().saveUnsafe(this);
	}
	
}
