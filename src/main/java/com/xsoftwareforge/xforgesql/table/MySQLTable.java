package com.xsoftwareforge.xforgesql.table;

import java.util.Collections;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import com.xsoftwareforge.xforgesql.builder.ForeignKey;
import com.xsoftwareforge.xforgesql.builder.Key;
import com.xsoftwareforge.xforgesql.builder.TableBuilder;
import com.xsoftwareforge.xforgesql.syntax.MySQLTableSyntax;
import com.xsoftwareforge.xforgesql.utils.ConfigValues;

public class MySQLTable {

    private String tableName;
    private String database;

    public MySQLTable(String tableName) {
        this(tableName, null);
    }

    public MySQLTable(String tableName, String database) {
        this.tableName = tableName;
        this.database = database;
    }

    public String getTableName() {
        return tableName;
    }
    
    public InsertQuery createTrigger(String triggerName, String triggerTiming, String triggerEvent, String triggerBody) {
    	return new InsertQuery(new MySQLTableSyntax(this).createTrigger(triggerName, triggerTiming, triggerEvent, triggerBody));
    }
    
    public InsertQuery dropTrigger(String triggerName) {
    	return new InsertQuery(new MySQLTableSyntax(this).dropTrigger(triggerName));
    }
    
    public InsertQuery createIndex(String indexName, boolean unique, String... columns) {
    	return new InsertQuery(new MySQLTableSyntax(this).createIndex(indexName, unique, columns));
    }
    
    public InsertQuery dropIndex(String indexName) {
    	return new InsertQuery(new MySQLTableSyntax(this).dropIndex(indexName));
    }

    public InsertQuery insert(String values) {
        return new InsertQuery(new MySQLTableSyntax(this).insert(values), MySQLTableSyntax.getEscapedValues(values));
    }

    public InsertQuery insertUpdate(String values) {
        return new InsertQuery(new MySQLTableSyntax(this).insertUpdate(values), Stream.of(MySQLTableSyntax.getEscapedValues(values), MySQLTableSyntax.getEscapedValues(values)).flatMap(Stream::of).toArray());
    }

    public InsertQuery insertIgnore(String values) {
        return new InsertQuery(new MySQLTableSyntax(this).insertIgnore(values), MySQLTableSyntax.getEscapedValues(values));
    }

    public InsertQuery insert(Object clazz, String add) {
        return new InsertQuery(new MySQLTableSyntax(this).insert(clazz, add), MySQLTableSyntax.getEscapedValues(MySQLTableSyntax.getSpiderList(clazz, add)));
    }

    public InsertQuery insert(Object clazz) {
        return new InsertQuery(new MySQLTableSyntax(this).insert(clazz), MySQLTableSyntax.getEscapedValues(MySQLTableSyntax.getSpiderList(clazz, "")));
    }

    public InsertQuery insertUpdate(Object clazz, String add) {
        return new InsertQuery(new MySQLTableSyntax(this).insertUpdate(clazz, add), Stream.of(MySQLTableSyntax.getEscapedValues(MySQLTableSyntax.getSpiderList(clazz, "")), MySQLTableSyntax.getEscapedValues(MySQLTableSyntax.getSpiderList(clazz, ""))).flatMap(Stream::of).toArray());
    }

    public InsertQuery insertUpdate(Object clazz) {
        return new InsertQuery(new MySQLTableSyntax(this).insertUpdate(clazz), Stream.of(MySQLTableSyntax.getEscapedValues(MySQLTableSyntax.getSpiderList(clazz, "")), MySQLTableSyntax.getEscapedValues(MySQLTableSyntax.getSpiderList(clazz, ""))).flatMap(Stream::of).toArray());
    }

    public InsertQuery insertIgnore(Object clazz, String add) {
        return new InsertQuery(new MySQLTableSyntax(this).insertIgnore(clazz, add), MySQLTableSyntax.getEscapedValues(MySQLTableSyntax.getSpiderList(clazz, add)));
    }

    public InsertQuery insertIgnore(Object clazz) {
        return new InsertQuery(new MySQLTableSyntax(this).insertIgnore(clazz), MySQLTableSyntax.getEscapedValues(MySQLTableSyntax.getSpiderList(clazz, "")));
    }

    public ResultQuery get(String where) {
        return new ResultQuery(new MySQLTableSyntax(this).get(where), MySQLTableSyntax.getEscapedValues(where));
    }
    
    
    
    public InsertQuery update(String what, String where) {
        Object[] escapedWhatValues = MySQLTableSyntax.getEscapedValues(what);
        Object[] escapedWhereValues = MySQLTableSyntax.getEscapedValues(where);
        
        return new InsertQuery(
            new MySQLTableSyntax(this).update(what, where), 
            Stream.of(escapedWhatValues, escapedWhereValues)
                  .flatMap(Stream::of)
                  .toArray()
        );
    }

    public InsertQuery update(Map<String, Object> data, String where) {
        StringBuilder what = new StringBuilder();
        for (Map.Entry<String, Object> entry : data.entrySet()) {
            if (what.length() > 0) {
                what.append(";");
            }

            what.append(entry.getKey()).append(":").append(MySQLTableSyntax.escapeValue(entry.getValue()));
        }

        return update(what.toString(), where);
    }

    public InsertQuery delete(String where) {
        return new InsertQuery(new MySQLTableSyntax(this).delete(where), MySQLTableSyntax.getEscapedValues(where));
    }

    public InsertQuery deleteAll() {
        return new InsertQuery(new MySQLTableSyntax(this).deleteAll());
    }

    public ResultQuery get() {
        return new ResultQuery(new MySQLTableSyntax(this).get());
    }

    public InsertQuery truncate() {
        return new InsertQuery(new MySQLTableSyntax(this).truncate());
    }

    public TableBuilder builder() {
        return new TableBuilder(getTableName(), getDatabase());
    }

    public String getTarget() {
        return (database != null ? "`" + database + "`." : "") + "`" + tableName + "`";
    }

    public String getDatabase() {
        return this.database;
    }

    public ResultQuery showColumn(String field) {
        return new ResultQuery(new MySQLTableSyntax(this).showColumn(field));
    }

    public InsertQuery changeColumn(String field, MySQLField newField) {
        return new InsertQuery(new MySQLTableSyntax(this).changeColumn(field, newField));
    }

    public InsertQuery setColumnDefault(String field, Object newDefault) {
        return new InsertQuery(new MySQLTableSyntax(this).setColumnDefault(field, newDefault));
    }

    public InsertQuery changeColumnType(MySQLField field) {
        return new InsertQuery(new MySQLTableSyntax(this).changeColumnType(field));
    }

    public InsertQuery addField(MySQLField field) {
        return new InsertQuery(new MySQLTableSyntax(this).addField(field));
    }

    public InsertQuery dropColumn(String field) {
        return new InsertQuery(new MySQLTableSyntax(this).dropColumn(field));
    }

    public InsertQuery dropPrimaryKey() {
        return new InsertQuery(new MySQLTableSyntax(this).dropPrimaryKey());
    }

    public InsertQuery dropKey(String key) {
        return new InsertQuery(new MySQLTableSyntax(this).dropKey(key));
    }

    public InsertQuery dropForeignKey(String foreignKey) {
        return new InsertQuery(new MySQLTableSyntax(this).dropForeignKey(foreignKey));
    }

    public InsertQuery addKey(Key key) {
        return new InsertQuery(new MySQLTableSyntax(this).addKey(key));
    }

    public InsertQuery addForeignKey(ForeignKey key) {
        return new InsertQuery(new MySQLTableSyntax(this).addForeignKey(key));
    }

    public InsertQuery drop() {
        return new InsertQuery(new MySQLTableSyntax(this).drop());
    }

    public ResultQuery describe() {
        return new ResultQuery(new MySQLTableSyntax(this).describe());
    }

    public ResultQuery showKeys() {
        return new ResultQuery(new MySQLTableSyntax(this).showKeys());
    }

    public boolean exists() {
        RecordResult query = new ResultQuery(new MySQLTableSyntax(this).exists(), getTableName(), getDatabase() != null ? getDatabase() : ConfigValues.MYSQL_DATABASE).sync();
        return query.getInt("count")[0] == 1;
    }

    public ResultQuery getLastInsertId() {
        return new ResultQuery("SELECT LAST_INSERT_ID()");
    }
    
    public ResultQuery getMaxValueForField(String fieldName) {
    	if (fieldName == null || fieldName.trim().isEmpty()) {
            throw new IllegalArgumentException("Field name cannot be null or empty");
        }

        // Simple validation to prevent SQL injection
        if (!fieldName.matches("[a-zA-Z0-9_]+")) {
            throw new IllegalArgumentException("Invalid field name");
        }

        return new ResultQuery(String.format("SELECT MAX(%s) AS %s FROM %s;", fieldName, fieldName, getTarget()));
    }

    // =========================================================================
    // Structured, fully-parameterized API (bypasses the "col:value;" DSL).
    //
    // Values may contain ANY characters, including ';' and ':'. Column names are
    // backtick-quoted via MySQLTableSyntax.quoteIdentifier. Column iteration order
    // follows the given map, so pass a LinkedHashMap when a stable order matters.
    // =========================================================================

    /**
     * Builds an {@code INSERT} from a column-to-value map.
     *
     * @param values non-empty map of column name to value
     */
    public InsertQuery insertValues(Map<String, Object> values) {
        requireNonEmpty(values, "values");
        String query = "INSERT INTO " + getTarget() + " (" + columnList(values) + ") VALUES ("
                + placeholders(values.size()) + ")";
        return new InsertQuery(query, valuesArray(values));
    }

    /**
     * Builds an {@code INSERT ... ON DUPLICATE KEY UPDATE} from a column-to-value map.
     *
     * @param values non-empty map of column name to value
     */
    public InsertQuery insertUpdateValues(Map<String, Object> values) {
        requireNonEmpty(values, "values");
        String query = "INSERT INTO " + getTarget() + " (" + columnList(values) + ") VALUES ("
                + placeholders(values.size()) + ") ON DUPLICATE KEY UPDATE " + assignmentList(values, ", ");
        Object[] base = valuesArray(values);
        return new InsertQuery(query, concat(base, base));
    }

    /**
     * Builds an {@code UPDATE ... SET ... [WHERE ...]} from column-to-value maps.
     * An empty or {@code null} {@code where} map updates <strong>all</strong> rows.
     *
     * @param what  non-empty map of column name to new value
     * @param where map of column name to value, AND-joined as equality conditions
     */
    public InsertQuery updateValues(Map<String, Object> what, Map<String, Object> where) {
        requireNonEmpty(what, "what");
        String query = "UPDATE " + getTarget() + " SET " + assignmentList(what, ", ");
        Object[] values = valuesArray(what);
        if (where != null && !where.isEmpty()) {
            query += " WHERE " + assignmentList(where, " AND ");
            values = concat(values, valuesArray(where));
        }
        return new InsertQuery(query, values);
    }

    /**
     * Builds a {@code SELECT * ... [WHERE ...]} from a column-to-value map.
     * An empty or {@code null} {@code where} map selects all rows.
     *
     * @param where map of column name to value, AND-joined as equality conditions
     */
    public ResultQuery getWhere(Map<String, Object> where) {
        if (where == null || where.isEmpty()) {
            return new ResultQuery("SELECT * FROM " + getTarget());
        }
        String query = "SELECT * FROM " + getTarget() + " WHERE " + assignmentList(where, " AND ");
        return new ResultQuery(query, valuesArray(where));
    }

    /**
     * Builds a {@code DELETE ... WHERE ...} from a column-to-value map. The map must
     * be non-empty; use {@link #deleteAll()} to delete every row.
     *
     * @param where non-empty map of column name to value, AND-joined as equality conditions
     */
    public InsertQuery deleteWhere(Map<String, Object> where) {
        requireNonEmpty(where, "where");
        String query = "DELETE FROM " + getTarget() + " WHERE " + assignmentList(where, " AND ");
        return new InsertQuery(query, valuesArray(where));
    }

    // --- structured-API helpers ---

    private static void requireNonEmpty(Map<String, Object> map, String name) {
        if (map == null || map.isEmpty()) {
            throw new IllegalArgumentException(name + " must not be null or empty");
        }
    }

    private static String columnList(Map<String, Object> data) {
        return data.keySet().stream().map(MySQLTableSyntax::quoteIdentifier).collect(Collectors.joining(", "));
    }

    private static String assignmentList(Map<String, Object> data, String connector) {
        return data.keySet().stream().map(k -> MySQLTableSyntax.quoteIdentifier(k) + "=?")
                .collect(Collectors.joining(connector));
    }

    private static String placeholders(int count) {
        return String.join(", ", Collections.nCopies(count, "?"));
    }

    private static Object[] valuesArray(Map<String, Object> data) {
        return data.values().toArray();
    }

    private static Object[] concat(Object[] a, Object[] b) {
        Object[] result = new Object[a.length + b.length];
        System.arraycopy(a, 0, result, 0, a.length);
        System.arraycopy(b, 0, result, a.length, b.length);
        return result;
    }
}
