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

	/**
	 * Optional {@link java.io.ObjectInputFilter} pattern applied when deserializing
	 * blob columns via {@link Serializer#deserialize(String)}.
	 * <p>
	 * Java's native deserialization is a remote-code-execution risk when the byte
	 * stream is attacker-influenced. When this is {@code null} (default) only
	 * baseline resource limits are enforced (depth/refs/size) without restricting
	 * classes &mdash; non-breaking, but it does <em>not</em> stop gadget chains.
	 * <p>
	 * For real protection set a strict allowlist, e.g.
	 * {@code "com.example.model.**;java.util.*;java.lang.*;!*"} (the trailing
	 * {@code !*} rejects everything else). See {@link java.io.ObjectInputFilter}
	 * for the pattern grammar.
	 */
	public static String DESERIALIZATION_FILTER_PATTERN = null;

	public static String MYSQL_HOST;
	public static int MYSQL_PORT;
	public static String MYSQL_DATABASE;
	public static String MYSQL_USER;
	public static String MYSQL_PASSWORD;
	
}
