package com.xsoftwareforge.xforgesql.syntax;

import java.io.Serializable;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map.Entry;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.json.simple.JSONObject;

import com.xsoftwareforge.xforgesql.ConnectionManager;
import com.xsoftwareforge.xforgesql.ConventionFormatter;
import com.xsoftwareforge.xforgesql.builder.ColumnType;
import com.xsoftwareforge.xforgesql.builder.Exclude;
import com.xsoftwareforge.xforgesql.builder.ExcludeField;
import com.xsoftwareforge.xforgesql.builder.ForeignKey;
import com.xsoftwareforge.xforgesql.builder.Join;
import com.xsoftwareforge.xforgesql.builder.Key;
import com.xsoftwareforge.xforgesql.builder.MySQLClass;
import com.xsoftwareforge.xforgesql.serializer.ClassSerializer;
import com.xsoftwareforge.xforgesql.table.MySQLField;
import com.xsoftwareforge.xforgesql.table.MySQLTable;
import com.xsoftwareforge.xforgesql.utils.Serializer;
import com.xsoftwareforge.xforgesql.utils.Utils;

/**
 * Builds SQL strings for {@link MySQLTable} operations.
 * <p>
 * Many methods here use a compact value DSL of the form
 * {@code "col:value;col2:value2"}: entries are separated by {@code ';'} and a
 * key/value pair by the first {@code ':'}. As a consequence a <strong>value must
 * not contain a {@code ';'}</strong> (a {@code ':'} inside a value is fine, only
 * the first one splits). Inputs that violate this now fail fast with an
 * {@link IllegalArgumentException} instead of producing a malformed query.
 * <p>
 * For values that may contain arbitrary characters, prefer the structured,
 * fully-parameterized API on {@link MySQLTable} (e.g.
 * {@link MySQLTable#insertValues(java.util.Map)},
 * {@link MySQLTable#updateValues(java.util.Map, java.util.Map)},
 * {@link MySQLTable#getWhere(java.util.Map)}), which bypasses this DSL entirely.
 */
public class MySQLTableSyntax {

  private String tableName;
  private String database;
  private static final String NULL_SENTINEL = "__XFORGESQL_NULL__";
  private static final String B64_SENTINEL = "__XFORGESQL_B64__";

	public MySQLTableSyntax(String tableName) {
		this(tableName, null);
	}

	public MySQLTableSyntax(String tableName, String database) {
		this.tableName = tableName;
		this.database = database;
	}

	public MySQLTableSyntax(MySQLTable table) {
		this(table.getTableName(), table.getDatabase());
	}
	
	public String showColumn(String columnName) {
		return "SHOW COLUMNS FROM " + getTarget() + " LIKE '" + columnName + "'";
	}

	public String insert(String values) {
		values = Utils.replaceLastSemicolon(values);
		if (!checkSyntax(values))
			throw new IllegalArgumentException("Syntax error for query " + values);

		String query = "INSERT INTO " + getTarget() + " (" + getEscapedKeys(values, ", ") + ") VALUES ("
				+ getPreparedValues(values, ", ") + ")";

		return query;
	}

	public String insertUpdate(String values) {
		values = Utils.replaceLastSemicolon(values);
		if (!checkSyntax(values))
			throw new IllegalArgumentException("Syntax error for query " + values);

		String query = "INSERT INTO " + getTarget() + " (" + getEscapedKeys(values, ", ") + ") VALUES ("
				+ getPreparedValues(values, ", ") + ") ON DUPLICATE KEY UPDATE " + getEscapedKeyValueList(values, ", ");

		return query;
	}

	public String insertIgnore(String values) {
		values = Utils.replaceLastSemicolon(values);
		if (!checkSyntax(values))
			throw new IllegalArgumentException("Syntax error for query " + values);

		String query = "INSERT IGNORE INTO " + getTarget() + " (" + getEscapedKeys(values, ", ") + ") VALUES ("
				+ getPreparedValues(values, ", ") + ")";

		return query;
	}

	public String insert(Object clazz, String add) {
		return insert(getSpiderList(clazz, add));
	}

	public String insert(Object clazz) {
		return insert(clazz, "");
	}

	public String insertUpdate(Object clazz, String add) {
		return insertUpdate(getSpiderList(clazz, add));
	}

	public String insertUpdate(Object clazz) {
		return insertUpdate(clazz, "");
	}

	public String insertIgnore(Object clazz, String add) {
		return insertIgnore(getSpiderList(clazz, add));
	}

	public String insertIgnore(Object clazz) {
		return insertIgnore(clazz, "");
	}
	
	public String get(String what, String where, Join join) {
	    validateInput(what, where);  // Gemeinsame Validierungsmethode
	    return buildQuery(what, join.getJoin(), where);
	}

	public String get(String what, String where) {
	    validateInput(what, where);  // Wiederverwendung der Validierungsmethode
	    return buildQuery(what, "", where);
	}

	public String get(String where) {
	    if (!checkSyntax(where)) {
	        throw new IllegalArgumentException("Syntax error in 'where' clause: " + where);
	    }
	    return buildQuery("*", "", where);
	}

	// Hilfsmethoden
	private void validateInput(String what, String where) {
	    if (!checkListSyntax(what) && !what.equalsIgnoreCase("*")) {
	        throw new IllegalArgumentException("Syntax error in 'what' clause: " + what);
	    }
	    if (!checkSyntax(where)) {
	        throw new IllegalArgumentException("Syntax error in 'where' clause: " + where);
	    }
	}
	
	private String buildQuery(String what, String joinClause, String where) {
	    String baseQuery = "SELECT %s FROM %s %s WHERE %s";
	    String fields = getEscapedKeys(what, ",");
	    String conditions = getEscapedKeyValueList(where, " AND ");
	    return String.format(baseQuery, fields, getTarget(), joinClause, conditions);
	}

	public String update(String what, String where) {
		what = Utils.replaceLastSemicolon(what);
		where = Utils.replaceLastSemicolon(where);

		if (!checkSyntax(what))
			throw new IllegalArgumentException("Syntax error for query " + what);

		if (!checkSyntax(where) && !where.equals(""))
			throw new IllegalArgumentException("Syntax error for query " + where);

		String query = "UPDATE " + getTarget() + " SET " + getEscapedKeyValueList(what, ",");

                if (!where.equals(""))
                        query += " WHERE " + getEscapedKeyValueList(where, " AND ");
		return query;
	}

	public String update(String what) {
		if (!checkSyntax(what))
			throw new IllegalArgumentException("Syntax error for query " + what);

		return update(what, "");
	}

	public String delete(String where) {
		if (!checkSyntax(where))
			throw new IllegalArgumentException("Syntax error for query " + where);

                String query = "DELETE FROM " + getTarget() + " WHERE " + getEscapedKeyValueList(where, " AND ");

		return query;
	}

	public String deleteAll() {
		return "DELETE FROM " + getTarget() + "";
	}

	public String get() {
		return "SELECT * FROM " + getTarget() + "";
	}

	public String truncate() {
		String query = "TRUNCATE " + getTarget() + "";
		return query;
	}

	public String getTarget() {
		return (database != null ? quoteIdentifier(database) + "." : "") + quoteIdentifier(tableName);
	}

	public String getDatabase() {
		return this.database;
	}

	/**
	 * Quotes a MySQL identifier (column/table name) with backticks, escaping any
	 * embedded backtick by doubling it. Use this whenever an identifier is
	 * interpolated into a query so it cannot break out of its quoting.
	 *
	 * @param identifier the raw identifier; must not be {@code null}
	 * @return the backtick-quoted identifier, e.g. {@code `my col`}
	 */
	public static String quoteIdentifier(String identifier) {
		if (identifier == null) {
			throw new IllegalArgumentException("identifier must not be null");
		}
		return "`" + identifier.replace("`", "``") + "`";
	}

	public String changeColumn(String field, MySQLField newField) {
		String query = "ALTER TABLE " + getTarget() + " CHANGE COLUMN " + quoteIdentifier(field) + " "
				+ quoteIdentifier(newField.getFieldName()) + " " + newField.getType()
				+ (newField.getLength() != 0 ? "(" + newField.getLength() + ")" : "");
		return query;
	}

	public String setColumnDefault(String field, Object newDefault) {
		String query = "ALTER TABLE " + getTarget() + " ALTER COLUMN " + quoteIdentifier(field);

		if (newDefault == null)
			query += " DROP DEFAULT";
		else {

			int defaultValue;

			try {

				defaultValue = Integer.parseInt(newDefault.toString());
				query += " SET DEFAULT " + defaultValue;

			} catch (Exception e) {

				query += " SET DEFAULT '" + newDefault.toString() + "'";

			}

		}

		return query;
	}

	public String changeColumnType(MySQLField field) {
		String query = "ALTER TABLE " + getTarget() + " MODIFY COLUMN " + quoteIdentifier(field.getFieldName()) + " "
				+ field.getType() + (field.getLength() != 0 ? "(" + field.getLength() + ")" : "");

		if (field.isAutoIncrement())
			query += " AUTO_INCREMENT";

		return query;
	}

	public String addField(MySQLField field) {
		String query = "ALTER TABLE " + getTarget() + " ADD COLUMN " + quoteIdentifier(field.getFieldName()) + " "
				+ field.getType() + (field.getLength() != 0 ? "(" + field.getLength() + ")" : "");

		if (!field.allowNull())
			query += " NOT NULL";
		if (field.getDefaultValue() != null) {

			int defaultValue;

			try {

				defaultValue = Integer.parseInt(field.getDefaultValue().toString());
				query += " DEFAULT " + defaultValue;

			} catch (Exception e) {

				query += " DEFAULT '" + field.getDefaultValue().toString() + "'";

			}

		}

		if (field.isAutoIncrement())
			query += " AUTO_INCREMENT";

		return query;
	}

	public String dropColumn(String field) {
		String query = "ALTER TABLE " + getTarget() + " DROP COLUMN " + quoteIdentifier(field);
		return query;
	}

	public String dropPrimaryKey() {
		String query = "ALTER TABLE " + getTarget() + " DROP PRIMARY KEY";
		return query;
	}

	public String dropKey(String key) {
		String query = "ALTER TABLE " + getTarget() + " DROP KEY " + quoteIdentifier(key);
		return query;
	}

	public String dropForeignKey(String foreignKey) {
		String query = "ALTER TABLE " + getTarget() + " DROP FOREIGN KEY " + quoteIdentifier(foreignKey);
		return query;
	}

	public String addKey(Key key) {
		String query = "ALTER TABLE " + getTarget() + " ADD ";

		String keys = "";

		for (int i = 0; i < key.getColumns().length; i++)
			keys += i == 0 ? quoteIdentifier(key.getColumns()[i]) : ", " + quoteIdentifier(key.getColumns()[i]);

		switch (key.getKeyType()) {
		case PRIMARY:
			query += "PRIMARY KEY (" + keys + ")";
			break;
		case UNIQUE:
			query += "UNIQUE KEY " + quoteIdentifier(key.getKeyName()) + " (" + keys + ")";
			break;
		default:
			break;
		}

		return query;
	}

	public String addForeignKey(ForeignKey key) {
		String query = "ALTER TABLE " + getTarget() + " ADD ";

		String targetC = "";

		for (int ii = 0; ii < key.getTargetColumns().length; ii++)
			targetC += ii == 0 ? quoteIdentifier(key.getTargetColumns()[ii])
					: ", " + quoteIdentifier(key.getTargetColumns()[ii]);

		String referenceC = "";

		for (int ii = 0; ii < key.getReferenceColumns().length; ii++)
			referenceC += ii == 0 ? quoteIdentifier(key.getReferenceColumns()[ii])
					: ", " + quoteIdentifier(key.getReferenceColumns()[ii]);

		query += "CONSTRAINT " + quoteIdentifier(key.getKeyName()) + " FOREIGN KEY (" + targetC + ") REFERENCES "
				+ quoteIdentifier(key.getRefrenceTable()) + " (" + referenceC + ") ON DELETE "
				+ key.getOnDelete().getAction() + " ON UPDATE " + key.getOnUpdate().getAction();

		return query;
	}

	public String drop() {
		String query = "DROP TABLE IF EXISTS " + getTarget();
		return query;
	}

	public String describe() {
		String query = "DESCRIBE " + getTarget();
		return query;
	}

	public String showKeys() {
		return "SHOW KEYS FROM " + getTarget();
	}

	private static boolean checkListSyntax(String raw) {
		return raw.matches("^[^;]+(;[^;])*");
	}

	private static boolean checkSyntax(String raw) {
		return raw.matches("^[^;:]+:[^;]+(;[^;:]+:[^;]+)*");
	}

	/**
	 * Extracts the key (column) part of each {@code key:value} entry. Keys are
	 * <strong>not</strong> backtick-quoted here, because this position also carries
	 * expressions, JSON {@code col>field} sub-keys and {@code OLD./NEW.} references
	 * in the DSL. Do not pass untrusted input as a column name here; use the
	 * structured API on {@link MySQLTable} for user-influenced identifiers.
	 */
	public static String getEscapedKeys(String raw, String connector) {
		return Stream.of(raw.split(";")).map(entry -> "" + entry.split(":", 2)[0].split(">")[0] + "")
				.collect(Collectors.joining(connector));
	}
	
	// Neue Methode hinzugefügt
    public static String escapeValue(Object value) {
        if (value == null) {
            return NULL_SENTINEL;
        }
//        if (value instanceof String) {
//            return "'" + value.toString().replace("'", "''") + "'";
//        }
        if (value instanceof Boolean) {
            return (Boolean) value ? "1" : "0";
        }
        return encodeValue(value.toString());
    }

    /**
     * Makes a raw value safe for the {@code "col:value;"} DSL. A {@code ';'} inside a value
     * would otherwise split the entry — producing either a fail-fast
     * {@link IllegalArgumentException} or, worse, an extra unquoted column name injected into
     * the generated SQL. Such values are wrapped Base64 behind a sentinel and unwrapped again
     * in {@link #decodeValue(String)} right before the parameter is bound, so what reaches the
     * database is still the original plain text.
     * <p>
     * Values without a {@code ';'} — the overwhelming majority — are returned unchanged, so
     * this is a no-op for existing callers.
     */
    public static String encodeValue(String value) {
        if (value == null || value.indexOf(';') < 0) {
            return value;
        }
        return B64_SENTINEL + Base64.getEncoder().encodeToString(value.getBytes(StandardCharsets.UTF_8));
    }

    /** Reverses {@link #encodeValue(String)}; returns anything else unchanged. */
    public static String decodeValue(String value) {
        if (value == null || !value.startsWith(B64_SENTINEL)) {
            return value;
        }
        try {
            return new String(Base64.getDecoder().decode(value.substring(B64_SENTINEL.length())),
                    StandardCharsets.UTF_8);
        } catch (IllegalArgumentException ex) {
            return value;
        }
    }

    /**
     * Normalizes a single raw DSL value before it is bound to a
     * {@link java.sql.PreparedStatement} parameter. Converts the null sentinel to
     * {@code null} and the boolean literals {@code true}/{@code false} (as produced
     * by object serialization) to {@code "1"}/{@code "0"}.
     * <p>
     * Uses exact-string matching on purpose: the previous implementation ran a blind
     * {@code String.replace("true","1")} over the whole joined value string, which
     * corrupted any value merely <em>containing</em> "true"/"false" (e.g. "construe").
     */
    private static Object normalizeValue(String value) {
        if (value != null && value.startsWith(B64_SENTINEL)) {
            // Only values that contain a ';' are ever encoded, so the decoded text can never
            // collide with the null/boolean sentinels below.
            return decodeValue(value);
        }
        if (NULL_SENTINEL.equals(value)) {
            return null;
        }
        if ("true".equals(value)) {
            return "1";
        }
        if ("false".equals(value)) {
            return "0";
        }
        return value;
    }

	@SuppressWarnings("unchecked")
	public static Object[] getEscapedValues(String raw) {
		HashMap<String, JSONObject> jsons = new HashMap<String, JSONObject>();
		StringBuilder builder = new StringBuilder(Stream.of(raw.split(";")).filter(entry -> {

			String key = entry.split(":", 2)[0];
			String value = entry.split(":", 2)[1];

			if (key.matches("[^>]+>[^>]+")) {
				String subkey = key.split(">")[0];
				JSONObject json = jsons.getOrDefault(subkey, new JSONObject());
				json.put(key.split(">", 2)[1], decodeValue(value));
				jsons.put(subkey, json);
				return false;
			}

			if (value.matches("^(OLD|NEW)(\\.{1})\\w([^\\.]*)"))
				return false;

			return true;

		}).map(entry -> entry.split(":", 2)[1]).collect(Collectors.joining(";")));

		// Re-encode the reserialized JSON: toJSONString() reintroduces any ';' from the
		// original value, which would otherwise be shredded by the split below.
		// normalizeValue decodes it again right before binding.
		if (!jsons.isEmpty())
			builder.append((builder.length() > 0 ? ";" : "") + jsons.values().stream()
					.map(json -> encodeValue(json.toJSONString())).collect(Collectors.joining(";")));

		String[] rawValues = builder.toString().split(";");
		Object[] values = new Object[rawValues.length];
		for (int i = 0; i < rawValues.length; i++) {
			values[i] = normalizeValue(rawValues[i]);
		}
		return values;

	}

	@SuppressWarnings("unchecked")
	public static String getEscapedKeyValueList(String raw, String connector) {

		StringBuilder builder = new StringBuilder(
				Stream.of(raw.split(";")).filter(entry -> !entry.split(":", 2)[0].matches("[^>]+>[^>]+")).map(entry -> {

					String key = entry.split(":", 2)[0];
					String value = entry.split(":", 2)[1];

					return "" + key + "=" + (value.matches("^(OLD|NEW)(\\.{1})\\w([^\\.]*)")
							? value.split("\\.")[0] + "." + value.split("\\.")[1] + "" : "?");

				}).collect(Collectors.joining(connector)));

		HashMap<String, JSONObject> jsons = new HashMap<String, JSONObject>();

		Stream.of(raw.split(";")).filter(entry -> entry.split(":", 2)[0].matches("[^>]+>[^>]+")).forEach(entry -> {

			String key = entry.split(":", 2)[0];
			String value = entry.split(":", 2)[1];

			String subkey = key.split(">")[0];

			JSONObject json = jsons.containsKey(subkey) ? jsons.get(subkey) : new JSONObject();
			json.put(key.split(">", 2)[1], decodeValue(value));

			jsons.put(subkey, json);

		});

		if (!jsons.isEmpty())
			builder.append((builder.length() > 0 ? connector : " ")
					+ jsons.keySet().stream().map(field -> "" + field + "=?").collect(Collectors.joining(connector)));

		// NOTE: this builds the SQL fragment "col=?" / "col=NEW.x"; all real values are
		// bound via PreparedStatement placeholders, so there is no boolean literal to
		// convert here. The previous blind replace("true"/"false") could only corrupt
		// column names that happened to contain those substrings.
		return builder.toString();

	}

	public static String getSpiderList(Object clazz, String add) {

		String list = "";

		boolean first = true;
		boolean adjust = clazz.getClass().isAnnotationPresent(MySQLClass.class)
				? clazz.getClass().getAnnotation(MySQLClass.class).adjustFields() : false;

		outer: for (int i = 0; i < clazz.getClass().getDeclaredFields().length; i++) {

			Field field = clazz.getClass().getDeclaredFields()[i];
			field.setAccessible(true);

			if ((!field.isAnnotationPresent(com.xsoftwareforge.xforgesql.builder.MySQLField.class)
					&& !clazz.getClass().isAnnotationPresent(MySQLClass.class))
					|| field.isAnnotationPresent(Exclude.class) || Modifier.isStatic(field.getModifiers()))
				continue;

			String fieldName = adjust ? ConventionFormatter.getMySQLName(field.getName()) : field.getName();

			try {
				if (ClassSerializer.hasSerializer(field.getType())) {

					for (int index = 0; index < ClassSerializer.getSerializer(field.getType())
							.serializeObject(fieldName, field.get(clazz)).size(); index++) {

						@SuppressWarnings("unchecked")
						Entry<String, Object> entry = (Entry<String, Object>) ClassSerializer
								.getSerializer(field.getType()).serializeObject(fieldName, field.get(clazz)).entrySet()
								.toArray()[index];

						if (field.isAnnotationPresent(ExcludeField.class))
							for (String exField : field.getAnnotation(ExcludeField.class).fields())
								if (entry.getKey().equals(exField))
									continue outer;

						String entryValue = encodeValue(String.valueOf(entry.getValue()));

						if (first) {
							list += entry.getKey() + ":" + entryValue;
							first = false;
						} else
							list += ";" + entry.getKey() + ":" + entryValue;

					}

				} else if (field.getType().isAnnotationPresent(MySQLClass.class)
						&& (field.isAnnotationPresent(com.xsoftwareforge.xforgesql.builder.MySQLField.class) ? field
								.getDeclaredAnnotation(com.xsoftwareforge.xforgesql.builder.MySQLField.class).serialize()
								: true)) {
					list += first ? getSpiderList(field.get(clazz), "") : ";" + getSpiderList(field.get(clazz), "");
				} else if (field.getType().isEnum() && ColumnType.getType(field.getType()) == ColumnType.NONE)
					list += first ? fieldName + ":" + ((Enum<?>) field.get(clazz)).name()
							: ";" + fieldName + ":" + ((Enum<?>) field.get(clazz)).name();
				else if (Serializable.class.isAssignableFrom(field.getType())
						&& ColumnType.getType(field.getType()) == ColumnType.NONE)
					list += first ? fieldName + ":" + encodeValue(Serializer.serialize(field.get(clazz)))
							: ";" + fieldName + ":" + encodeValue(Serializer.serialize(field.get(clazz)));
				else
					list += first ? fieldName + ":" + encodeValue(field.get(clazz).toString())
							: ";" + fieldName + ":" + encodeValue(field.get(clazz).toString());

			} catch (IllegalArgumentException e) {
			} catch (IllegalAccessException e) {
			}

			first = false;

		}

		if (!add.equals(""))
			list += ";" + add;

		return list;
	}

	public static String getPreparedValues(String raw, String connector) {
		return Stream.of(raw.split(";")).map(entry -> "?").collect(Collectors.joining(connector));
	}

	public String exists() {
		return "SELECT count(*) as count FROM information_schema.tables WHERE table_name=? AND table_schema=?";
	}
	
	public String createTrigger(String triggerName, String triggerTiming, String triggerEvent, String triggerBody) {
	    if (!triggerTiming.matches("BEFORE|AFTER") || !triggerEvent.matches("INSERT|UPDATE|DELETE")) {
	        throw new IllegalArgumentException("Invalid trigger timing or event");
	    }

	    String query = "CREATE TRIGGER " + quoteIdentifier(triggerName) + " "
	                 + triggerTiming + " " + triggerEvent + " ON " + getTarget() + " "
	                 + "FOR EACH ROW " + triggerBody;

	    return query;
	}
	
	public String dropTrigger(String triggerName) {
	    String query = "DROP TRIGGER IF EXISTS " + quoteIdentifier(triggerName);
	    return query;
	}
	
	public String createIndex(String indexName, boolean unique, String... columns) {
	    if (columns == null || columns.length == 0) {
	        throw new IllegalArgumentException("You must provide at least one column for the index");
	    }

	    String columnList = Stream.of(columns).map(MySQLTableSyntax::quoteIdentifier).collect(Collectors.joining(", "));
	    String uniquePrefix = unique ? "UNIQUE " : "";

	    String query = "CREATE " + uniquePrefix + "INDEX " + quoteIdentifier(indexName) + " ON " + getTarget()
	                 + " (" + columnList + ")";
	    return query;
	}

	
	public String dropIndex(String indexName) {
	    if (indexName == null || indexName.trim().isEmpty()) {
	        throw new IllegalArgumentException("Index name must not be empty");
	    }

	    String query = "ALTER TABLE " + getTarget() + " DROP INDEX " + quoteIdentifier(indexName);
	    return query;
	}
}
