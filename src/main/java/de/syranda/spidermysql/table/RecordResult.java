package de.syranda.spidermysql.table;

import java.io.Serializable;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Modifier;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map.Entry;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

import org.json.simple.JSONObject;
import org.json.simple.parser.JSONParser;

import de.syranda.spidermysql.ConnectionManager;
import de.syranda.spidermysql.ConventionFormatter;
import de.syranda.spidermysql.builder.ColumnType;
import de.syranda.spidermysql.builder.Exclude;
import de.syranda.spidermysql.builder.ExcludeField;
import de.syranda.spidermysql.builder.MySQLClass;
import de.syranda.spidermysql.exceptions.QueryNotExecutedException;
import de.syranda.spidermysql.serializer.ClassSerializer;
import de.syranda.spidermysql.utils.Serializer;

/**
 * Class for better {@link ResultSet} handling with strict and clear error behavior.
 * @deprecated Migriert nach {@code com.xsoftwareforge.xforgesql} (XForgeSQL). Teil der Legacy-SpiderMySQL-API, wird in einem kuenftigen Release entfernt.
 */
@Deprecated
public class RecordResult {

    private final HashMap<String, Object[]> results = new HashMap<>();
    private final HashMap<Class<?>, Object[]> resultsClasses = new HashMap<>();
    private int size = 0;
    private int index = -1;

    /**
     * If true, methods that have an *OrDefault variant* will use the given default
     * instead of throwing. Base get* methods remain strict by design.
     */
    private final boolean lenientDefaults;

    public RecordResult(ResultSet rs) {
        this(rs, false);
    }

    public RecordResult(ResultSet rs, boolean lenientDefaults) {
        this.lenientDefaults = lenientDefaults;
        if (rs == null) {
            throw new QueryNotExecutedException("Cannot create RecordResult from null ResultSet");
        }
        try {
            rs.last();
            size = rs.getRow();
            rs.beforeFirst();
            int idx = 0;

            resultSetCheck:
            while (rs.next()) {
                for (int i = 1; i <= rs.getMetaData().getColumnCount(); i++) {
                    String columnName = rs.getMetaData().getColumnName(i);
                    results.computeIfAbsent(columnName, k -> new Object[size]);
                    results.get(columnName)[idx] = rs.getObject(columnName);
                }
                idx++;
            }
        } catch (SQLException e) {
            ConnectionManager.handleException(e, false);
        } finally {
            try { rs.close(); } catch (Exception ignored) {}
        }
    }

    // =========================
    // Public low-level accessors
    // =========================

    public Object[] getObject(String col) {
        ensureColumnExists(col);
        return results.get(col);
    }

    public Object getFirstObject(String col) {
        ensureNotEmpty();
        return valueAt(col, 0);
    }

    public boolean[] getBoolean(String col) {
        int n = getSize();
        boolean[] res = new boolean[n];
        for (int i = 0; i < n; i++) {
            Object v = valueAt(col, i);
            res[i] = parseBoolean(v, col, i);
        }
        return res;
    }

    public boolean getFirstBoolean(String col) {
        return getBoolean(col)[0];
    }

    public String[] getString(String col) {
        int n = getSize();
        String[] res = new String[n];
        if (isJsonPath(col)) {
            String base = baseOf(col);
            String key = keyOf(col);
            JSONObject[] objs = getJSONObject(base);
            for (int i = 0; i < n; i++) {
                JSONObject o = objs[i];
                if (o == null) {
                    res[i] = null; // keep historical behavior for String: nulls propagate
                } else {
                    Object vv = o.get(key);
                    res[i] = vv != null ? vv.toString() : null;
                }
            }
        } else {
            for (int i = 0; i < n; i++) {
                Object v = results.get(col)[i];
                res[i] = v != null ? v.toString() : null;
            }
        }
        return res;
    }

    public String getFirstString(String col) {
        return getString(col)[0];
    }

    public UUID[] getUUID(String col) {
        return Arrays.stream(getString(col))
                .map(s -> parseUUID(s, col))
                .toArray(UUID[]::new);
    }

    public UUID getFirstUUID(String col) {
        return getUUID(col)[0];
    }

    public int[] getInt(String col) {
        int n = getSize();
        int[] res = new int[n];
        if (isJsonPath(col)) {
            String base = baseOf(col);
            String key = keyOf(col);
            JSONObject[] objs = getJSONObject(base);
            for (int i = 0; i < n; i++) {
                Object vv = requireJsonValue(objs[i], base, key, i);
                res[i] = parseInt(vv, col, i);
            }
        } else {
            for (int i = 0; i < n; i++) {
                Object v = valueAt(col, i);
                res[i] = parseInt(v, col, i);
            }
        }
        return res;
    }

    public int getFirstInt(String col) {
        return getInt(col)[0];
    }

    public double[] getDouble(String col) {
        int n = getSize();
        double[] res = new double[n];
        if (isJsonPath(col)) {
            String base = baseOf(col);
            String key = keyOf(col);
            JSONObject[] objs = getJSONObject(base);
            for (int i = 0; i < n; i++) {
                Object vv = requireJsonValue(objs[i], base, key, i);
                res[i] = parseDouble(vv, col, i);
            }
        } else {
            for (int i = 0; i < n; i++) {
                Object v = valueAt(col, i);
                res[i] = parseDouble(v, col, i);
            }
        }
        return res;
    }

    public double getFirstDouble(String col) {
        return getDouble(col)[0];
    }

    public long[] getLong(String col) {
        int n = getSize();
        long[] res = new long[n];
        if (isJsonPath(col)) {
            String base = baseOf(col);
            String key = keyOf(col);
            JSONObject[] objs = getJSONObject(base);
            for (int i = 0; i < n; i++) {
                Object vv = requireJsonValue(objs[i], base, key, i);
                res[i] = parseLong(vv, col, i);
            }
        } else {
            for (int i = 0; i < n; i++) {
                Object v = valueAt(col, i);
                res[i] = parseLong(v, col, i);
            }
        }
        return res;
    }

    public long getFirstLong(String col) {
        return getLong(col)[0];
    }

    public Object[] getBlob(String col) {
        int n = getSize();
        Object[] res = new Object[n];
        if (isJsonPath(col)) {
            String base = baseOf(col);
            String key = keyOf(col);
            JSONObject[] objs = getJSONObject(base);
            for (int i = 0; i < n; i++) {
                Object vv = requireJsonValue(objs[i], base, key, i);
                res[i] = deserializeBlob(vv, col, i);
            }
        } else {
            for (int i = 0; i < n; i++) {
                Object v = results.get(col)[i];
                res[i] = (v == null ? null : deserializeBlob(v, col, i));
            }
        }
        return res;
    }

    public Object getFirstBlob(String col) { return getBlob(col)[0]; }

    public JSONObject[] getJSONObject(String col) {
        ensureColumnExists(col);
        int n = getSize();
        JSONObject[] res = new JSONObject[n];
        for (int i = 0; i < n; i++) {
            Object v = results.get(col)[i];
            if (v == null) {
                res[i] = null; // preserve historical behavior here; consumers can enforce non-null via requireJsonValue
                continue;
            }
            try {
                res[i] = (JSONObject) new JSONParser().parse(v.toString());
            } catch (Exception e) {
                throw new IllegalArgumentException(errPrefix(col, i) + "Invalid JSON: '" + truncate(v) + "'", e);
            }
        }
        return res;
    }

    public JSONObject getFirstJSONObject(String col) { return getJSONObject(col)[0]; }

    public int getSize() { return size; }

    @SuppressWarnings({"unchecked", "rawtypes"})
    public Object[] getObjectFromType(Class<?> clazz) {
        if (resultsClasses.containsKey(clazz)) return resultsClasses.get(clazz);
        Object[] ret = new Object[getSize()];
        if (!clazz.isAnnotationPresent(MySQLClass.class)) {
            resultsClasses.put(clazz, ret);
            return ret;
        }
        boolean adjust = clazz.getAnnotation(MySQLClass.class).adjustFields();
        for (int i = 0; i < ret.length; i++) {
            try {
                Constructor<?> constructor = clazz.getDeclaredConstructor();
                constructor.setAccessible(true);
                ret[i] = constructor.newInstance();
            } catch (InstantiationException | IllegalAccessException | NoSuchMethodException | InvocationTargetException e) {
                ConnectionManager.handleException(e, false);
            }

            for (Field field : clazz.getDeclaredFields()) {
                if (field.isAnnotationPresent(Exclude.class) || Modifier.isStatic(field.getModifiers())) continue;
                String fieldName = adjust ? ConventionFormatter.getMySQLName(field.getName()) : field.getName();

                if (ClassSerializer.hasSerializer(field.getType())) {
                    ClassSerializer<?> serializer = ClassSerializer.getSerializer(field.getType());
                    HashMap<String, Object> deserialize = new HashMap<>();
                    HashMap<String, Class<?>> pattern = serializer.getPattern(fieldName);
                    if (field.isAnnotationPresent(ExcludeField.class)) {
                        for (String exField : field.getAnnotation(ExcludeField.class).fields()) {
                            pattern.remove(exField);
                        }
                    }
                    for (Entry<String, Class<?>> entry : pattern.entrySet()) {
                        String col = entry.getKey();
                        ensureColumnExists(col);
                        deserialize.put(col, results.get(col)[i]);
                    }
                    try {
                        field.setAccessible(true);
                        field.set(ret[i], serializer.deserialize(fieldName, deserialize));
                    } catch (IllegalArgumentException | IllegalAccessException e) {
                        ConnectionManager.handleException(e, false);
                    }
                } else {
                    try {
                        field.setAccessible(true);
                        if (!hasColumn(fieldName)) continue; // column not present
                        Object raw = results.get(fieldName)[i];
                        if (raw == null) continue; // keep default

                        if (field.getType().isEnum()) {
                            field.set(ret[i], Enum.valueOf((Class<Enum>) field.getType(), raw.toString()));
                        } else if (Serializable.class.isAssignableFrom(field.getType()) && ColumnType.getType(field.getType()) == ColumnType.NONE) {
                            field.set(ret[i], deserializeBlob(raw, fieldName, i));
                        } else if (field.getType().equals(boolean.class) || field.getType().equals(Boolean.class)) {
                            field.set(ret[i], parseBoolean(raw, fieldName, i));
                        } else {
                            field.set(ret[i], raw);
                        }
                    } catch (IllegalArgumentException | IllegalAccessException e) {
                        ConnectionManager.handleException(e, false);
                    }
                }
            }
        }
        resultsClasses.put(clazz, ret);
        return ret;
    }

    @SuppressWarnings("unchecked")
    public <N> N getFirstObjectFromType(Class<N> clazz) {
        ensureNotEmpty();
        return (N) getObjectFromType(clazz)[0];
    }

    public <T extends Enum<T>> Object[] getEnum(Class<T> enumType, String col) {
        int n = getSize();
        Object[] ret = new Object[n];
        if (isJsonPath(col)) {
            String base = baseOf(col);
            String key = keyOf(col);
            JSONObject[] objs = getJSONObject(base);
            for (int i = 0; i < n; i++) {
                Object vv = requireJsonValue(objs[i], base, key, i);
                ret[i] = parseEnum(enumType, vv, col, i);
            }
        } else {
            for (int i = 0; i < n; i++) {
                Object v = valueAt(col, i);
                ret[i] = parseEnum(enumType, v, col, i);
            }
        }
        return ret;
    }

    @SuppressWarnings("unchecked")
    public <T extends Enum<T>> T getFirstEnum(Class<T> enumType, String col) { return (T) getEnum(enumType, col)[0]; }

    // =========================
    // Iteration helpers
    // =========================

    public boolean next() {
        index++;
        return index < getSize();
    }

    public Object getCurrentObject(String col) { return getObject(col)[index]; }
    public boolean getCurrentBoolean(String col) { return getBoolean(col)[index]; }
    public String getCurrentString(String col) { return getString(col)[index]; }
    public int getCurrentInt(String col) { return getInt(col)[index]; }
    public double getCurrentDouble(String col) { return getDouble(col)[index]; }
    public long getCurrentLong(String col) { return getLong(col)[index]; }
    public Object getCurrentBlob(String col) { return getBlob(col)[index]; }
    @SuppressWarnings("unchecked")
    public <N> N getCurrentObjectFromType(Class<N> clazz) { return (N) getObjectFromType(clazz)[index]; }
    public JSONObject getCurrentJSONObject(String col) { return getJSONObject(col)[index]; }
    @SuppressWarnings("unchecked")
    public <T extends Enum<T>> T getCurrentEnum(Class<T> enumType, String col) { return (T) getEnum(enumType, col)[index]; }

    public int getIndex() { return index; }
    public void resetIndex() { index = -1; }

    public Set<String> getColumnNames() { return results.keySet(); }

    public boolean isEmpty() { return getSize() == 0; }

    public boolean hasColumn(String col) { return results.containsKey(col); }

    // =========================
    // Lenient OrDefault variants (optional convenience)
    // =========================

    public Integer getFirstIntOrDefault(String col, Integer def) {
        try { return getFirstInt(col); } catch (RuntimeException e) { return lenientDefaults ? def : rethrow(e); }
    }

    public Long getFirstLongOrDefault(String col, Long def) {
        try { return getFirstLong(col); } catch (RuntimeException e) { return lenientDefaults ? def : rethrow(e); }
    }

    public Double getFirstDoubleOrDefault(String col, Double def) {
        try { return getFirstDouble(col); } catch (RuntimeException e) { return lenientDefaults ? def : rethrow(e); }
    }

    public Boolean getFirstBooleanOrDefault(String col, Boolean def) {
        try { return getFirstBoolean(col); } catch (RuntimeException e) { return lenientDefaults ? def : rethrow(e); }
    }

    public String getFirstStringOrDefault(String col, String def) {
        try { return getFirstString(col); } catch (RuntimeException e) { return lenientDefaults ? def : rethrow(e); }
    }
    // =========================
    // Nullable & defaulting bulk variants (preserve nulls or fill defaults)
    // =========================

    public Long[] getLongNullable(String col) {
        int n = getSize();
        Long[] res = new Long[n];
        if (isJsonPath(col)) {
            String base = baseOf(col);
            String key = keyOf(col);
            JSONObject[] objs = getJSONObject(base);
            for (int i = 0; i < n; i++) {
                JSONObject o = objs[i];
                Object vv = (o == null) ? null : o.get(key);
                res[i] = (vv == null) ? null : parseLong(vv, base + ">" + key, i);
            }
        } else {
            ensureColumnExists(col);
            for (int i = 0; i < n; i++) {
                Object v = results.get(col)[i];
                res[i] = (v == null) ? null : parseLong(v, col, i);
            }
        }
        return res;
    }

    public Integer[] getIntNullable(String col) {
        int n = getSize();
        Integer[] res = new Integer[n];
        if (isJsonPath(col)) {
            String base = baseOf(col);
            String key = keyOf(col);
            JSONObject[] objs = getJSONObject(base);
            for (int i = 0; i < n; i++) {
                JSONObject o = objs[i];
                Object vv = (o == null) ? null : o.get(key);
                res[i] = (vv == null) ? null : parseInt(vv, base + ">" + key, i);
            }
        } else {
            ensureColumnExists(col);
            for (int i = 0; i < n; i++) {
                Object v = results.get(col)[i];
                res[i] = (v == null) ? null : parseInt(v, col, i);
            }
        }
        return res;
    }

    public Double[] getDoubleNullable(String col) {
        int n = getSize();
        Double[] res = new Double[n];
        if (isJsonPath(col)) {
            String base = baseOf(col);
            String key = keyOf(col);
            JSONObject[] objs = getJSONObject(base);
            for (int i = 0; i < n; i++) {
                JSONObject o = objs[i];
                Object vv = (o == null) ? null : o.get(key);
                res[i] = (vv == null) ? null : parseDouble(vv, base + ">" + key, i);
            }
        } else {
            ensureColumnExists(col);
            for (int i = 0; i < n; i++) {
                Object v = results.get(col)[i];
                res[i] = (v == null) ? null : parseDouble(v, col, i);
            }
        }
        return res;
    }

    public Boolean[] getBooleanNullable(String col) {
        int n = getSize();
        Boolean[] res = new Boolean[n];
        if (isJsonPath(col)) {
            String base = baseOf(col);
            String key = keyOf(col);
            JSONObject[] objs = getJSONObject(base);
            for (int i = 0; i < n; i++) {
                JSONObject o = objs[i];
                Object vv = (o == null) ? null : o.get(key);
                res[i] = (vv == null) ? null : parseBoolean(vv, base + ">" + key, i);
            }
        } else {
            ensureColumnExists(col);
            for (int i = 0; i < n; i++) {
                Object v = results.get(col)[i];
                res[i] = (v == null) ? null : parseBoolean(v, col, i);
            }
        }
        return res;
    }

    public long[] getLongOrDefault(String col, long def) {
        int n = getSize();
        long[] res = new long[n];
        if (isJsonPath(col)) {
            String base = baseOf(col);
            String key = keyOf(col);
            JSONObject[] objs = getJSONObject(base);
            for (int i = 0; i < n; i++) {
                JSONObject o = objs[i];
                Object vv = (o == null) ? null : o.get(key);
                res[i] = (vv == null) ? def : parseLong(vv, base + ">" + key, i);
            }
        } else {
            ensureColumnExists(col);
            for (int i = 0; i < n; i++) {
                Object v = results.get(col)[i];
                res[i] = (v == null) ? def : parseLong(v, col, i);
            }
        }
        return res;
    }

    public int[] getIntOrDefault(String col, int def) {
        int n = getSize();
        int[] res = new int[n];
        if (isJsonPath(col)) {
            String base = baseOf(col);
            String key = keyOf(col);
            JSONObject[] objs = getJSONObject(base);
            for (int i = 0; i < n; i++) {
                JSONObject o = objs[i];
                Object vv = (o == null) ? null : o.get(key);
                res[i] = (vv == null) ? def : parseInt(vv, base + ">" + key, i);
            }
        } else {
            ensureColumnExists(col);
            for (int i = 0; i < n; i++) {
                Object v = results.get(col)[i];
                res[i] = (v == null) ? def : parseInt(v, col, i);
            }
        }
        return res;
    }

    public double[] getDoubleOrDefault(String col, double def) {
        int n = getSize();
        double[] res = new double[n];
        if (isJsonPath(col)) {
            String base = baseOf(col);
            String key = keyOf(col);
            JSONObject[] objs = getJSONObject(base);
            for (int i = 0; i < n; i++) {
                JSONObject o = objs[i];
                Object vv = (o == null) ? null : o.get(key);
                res[i] = (vv == null) ? def : parseDouble(vv, base + ">" + key, i);
            }
        } else {
            ensureColumnExists(col);
            for (int i = 0; i < n; i++) {
                Object v = results.get(col)[i];
                res[i] = (v == null) ? def : parseDouble(v, col, i);
            }
        }
        return res;
    }

    public boolean[] getBooleanOrDefault(String col, boolean def) {
        int n = getSize();
        boolean[] res = new boolean[n];
        if (isJsonPath(col)) {
            String base = baseOf(col);
            String key = keyOf(col);
            JSONObject[] objs = getJSONObject(base);
            for (int i = 0; i < n; i++) {
                JSONObject o = objs[i];
                Object vv = (o == null) ? null : o.get(key);
                res[i] = (vv == null) ? def : parseBoolean(vv, base + ">" + key, i);
            }
        } else {
            ensureColumnExists(col);
            for (int i = 0; i < n; i++) {
                Object v = results.get(col)[i];
                res[i] = (v == null) ? def : parseBoolean(v, col, i);
            }
        }
        return res;
    }

    public Long getFirstLongOrNull(String col) { Long[] a = getLongNullable(col); return a.length == 0 ? null : a[0]; }
    public Integer getFirstIntOrNull(String col) { Integer[] a = getIntNullable(col); return a.length == 0 ? null : a[0]; }
    public Double getFirstDoubleOrNull(String col) { Double[] a = getDoubleNullable(col); return a.length == 0 ? null : a[0]; }
    public Boolean getFirstBooleanOrNull(String col) { Boolean[] a = getBooleanNullable(col); return a.length == 0 ? null : a[0]; }

    // =========================
    // Private helpers
    // =========================

    private void ensureNotEmpty() {
        if (getSize() == 0) throw new IllegalStateException("RecordResult is empty");
    }

    private void ensureColumnExists(String col) {
        if (!results.containsKey(col)) {
            throw new IllegalArgumentException("Column not found: '" + col + "'. Available: " + results.keySet());
        }
    }

    private Object valueAt(String col, int i) {
        ensureColumnExists(col);
        Object v = results.get(col)[i];
        if (v == null) throw new IllegalStateException(errPrefix(col, i) + "Value is null");
        return v;
    }

    private String errPrefix(String col, int i) {
        return "[col=" + col + ", row=" + i + "] ";
    }

    private static boolean isJsonPath(String col) {
        return col != null && col.matches("[^>]+>[^>]+");
    }

    private static String baseOf(String col) { return col.split(">")[0]; }
    private static String keyOf(String col) { return col.split(">", 2)[1]; }

    private Object requireJsonValue(JSONObject obj, String baseCol, String key, int row) {
        if (obj == null) throw new IllegalStateException(errPrefix(baseCol, row) + "JSON object is null");
        Object v = obj.get(key);
        if (v == null) throw new IllegalStateException(errPrefix(baseCol + ">" + key, row) + "JSON key missing or null");
        return v;
    }

    private boolean parseBoolean(Object v, String col, int row) {
        if (v instanceof Boolean) return (Boolean) v;
        String s = v.toString().trim().toLowerCase();
        switch (s) {
            case "1": case "true": case "t": case "yes": case "y": return true;
            case "0": case "false": case "f": case "no": case "n": return false;
            default:
                try {
                    return Integer.parseInt(s) != 0;
                } catch (NumberFormatException ex) {
                    throw new IllegalArgumentException(errPrefix(col, row) + "Cannot parse boolean from '" + truncate(v) + "'");
                }
        }
    }

    private int parseInt(Object v, String col, int row) {
        if (v instanceof Number) return ((Number) v).intValue();
        try { return Integer.parseInt(v.toString().trim()); }
        catch (Exception e) { throw new IllegalArgumentException(errPrefix(col, row) + "Cannot parse int from '" + truncate(v) + "'", e); }
    }

    private long parseLong(Object v, String col, int row) {
        if (v instanceof Number) return ((Number) v).longValue();
        try { return Long.parseLong(v.toString().trim()); }
        catch (Exception e) { throw new IllegalArgumentException(errPrefix(col, row) + "Cannot parse long from '" + truncate(v) + "'", e); }
    }

    private double parseDouble(Object v, String col, int row) {
        if (v instanceof Number) return ((Number) v).doubleValue();
        try { return Double.parseDouble(v.toString().trim()); }
        catch (Exception e) { throw new IllegalArgumentException(errPrefix(col, row) + "Cannot parse double from '" + truncate(v) + "'", e); }
    }

    private UUID parseUUID(String s, String col) {
        Objects.requireNonNull(s, "UUID string is null for column '" + col + "'");
        try { return UUID.fromString(s); }
        catch (Exception e) { throw new IllegalArgumentException("Invalid UUID in column '" + col + "': '" + truncate(s) + "'", e); }
    }

    private Object deserializeBlob(Object v, String col, int row) {
        try { return Serializer.deserialize(v.toString()); }
        catch (Exception e) { throw new IllegalArgumentException(errPrefix(col, row) + "Blob deserialization failed from '" + truncate(v) + "'", e); }
    }

    private static String truncate(Object v) {
        String s = String.valueOf(v);
        return s.length() > 120 ? s.substring(0, 117) + "..." : s;
    }

    @SuppressWarnings("unchecked")
    private <T extends Enum<T>> T parseEnum(Class<T> enumType, Object v, String col, int row) {
        if (v == null) throw new IllegalStateException(errPrefix(col, row) + "Enum source is null");
        try { return (T) Enum.valueOf(enumType, v.toString()); }
        catch (Exception e) { throw new IllegalArgumentException(errPrefix(col, row) + "Invalid enum value '" + truncate(v) + "' for " + enumType.getSimpleName(), e); }
    }

    // helper for OrDefault methods: rethrow or return null depending on lenient flag
    private <T> T rethrow(RuntimeException e) { throw e; }
}
