package com.xsoftwareforge.xforgesql.utils;

public class ConfigValues {

	public static boolean LOG_QUERY = false;

	/**
	 * Optional package prefix used to derive a short "caller hint" for diagnostic
	 * logging of failed/queued writes. When a query originates from a class under
	 * this prefix, the next package segment is logged as the hint
	 * (e.g. prefix "com.example." + caller "com.example.economy.Foo" -> hint "economy").
	 * <p>
	 * Defaults to {@code null} (disabled): in that case only the full caller class
	 * is logged. Set this once at startup if you want the short hint.
	 */
	public static String CALLER_PACKAGE_HINT_PREFIX = null;

	public static String MYSQL_HOST;
	public static int MYSQL_PORT;
	public static String MYSQL_DATABASE;
	public static String MYSQL_USER;
	public static String MYSQL_PASSWORD;
	
}
