package de.syranda.spidermysql.provider;

/**
 * @deprecated Migriert nach {@code com.xsoftwareforge.xforgesql} (XForgeSQL). Teil der Legacy-SpiderMySQL-API, wird in einem kuenftigen Release entfernt.
 */
@Deprecated
public class ProvidedObject<N> {

	private N object;
	private long lastAccess = System.currentTimeMillis();
	
	public ProvidedObject(N object) {
		this.object = object;
	}
	
	protected N getSilent() {
		return object;
	}
	
	public N get() {
		this.lastAccess = System.currentTimeMillis();
		return this.object;
	}
	
	public long getLastAccess() {
		return lastAccess;
	}
	
}
