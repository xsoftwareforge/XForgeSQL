package com.xsoftwareforge.xforgesql.table;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.sql.Types;

import javax.sql.rowset.CachedRowSet;
import javax.sql.rowset.RowSetMetaDataImpl;
import javax.sql.rowset.RowSetProvider;

import org.junit.jupiter.api.Test;

import com.xsoftwareforge.xforgesql.exceptions.QueryNotExecutedException;

/**
 * Exercises RecordResult against an in-memory CachedRowSet (JDK built-in, no DB).
 */
class RecordResultTest {

    enum Color {
        RED, GREEN
    }

    /** Two rows with mixed column types, including a JSON-bearing varchar column. */
    private CachedRowSet sampleRows() throws Exception {
        RowSetMetaDataImpl md = new RowSetMetaDataImpl();
        md.setColumnCount(6);
        md.setColumnName(1, "id");
        md.setColumnType(1, Types.INTEGER);
        md.setColumnName(2, "name");
        md.setColumnType(2, Types.VARCHAR);
        md.setColumnName(3, "score");
        md.setColumnType(3, Types.DOUBLE);
        md.setColumnName(4, "big");
        md.setColumnType(4, Types.BIGINT);
        md.setColumnName(5, "flag");
        md.setColumnType(5, Types.INTEGER);
        md.setColumnName(6, "data");
        md.setColumnType(6, Types.VARCHAR);

        CachedRowSet rs = RowSetProvider.newFactory().createCachedRowSet();
        rs.setMetaData(md);

        rs.moveToInsertRow();
        rs.updateInt(1, 1);
        rs.updateString(2, "Alice");
        rs.updateDouble(3, 1.5);
        rs.updateLong(4, 100L);
        rs.updateInt(5, 1);
        rs.updateString(6, "{\"x\":7,\"label\":\"hi\"}");
        rs.insertRow();

        rs.moveToInsertRow();
        rs.updateInt(1, 2);
        rs.updateString(2, "Bob");
        rs.updateDouble(3, 2.5);
        rs.updateLong(4, 200L);
        rs.updateInt(5, 0);
        rs.updateString(6, "{\"x\":8,\"label\":\"yo\"}");
        rs.insertRow();

        rs.moveToCurrentRow();
        rs.beforeFirst();
        return rs;
    }

    private CachedRowSet singleColumn(String name, int type, Object value) throws Exception {
        RowSetMetaDataImpl md = new RowSetMetaDataImpl();
        md.setColumnCount(1);
        md.setColumnName(1, name);
        md.setColumnType(1, type);
        CachedRowSet rs = RowSetProvider.newFactory().createCachedRowSet();
        rs.setMetaData(md);
        rs.moveToInsertRow();
        rs.updateObject(1, value);
        rs.insertRow();
        rs.moveToCurrentRow();
        rs.beforeFirst();
        return rs;
    }

    @Test
    void rejectsNullResultSet() {
        assertThrows(QueryNotExecutedException.class, () -> new RecordResult(null));
    }

    @Test
    void readsTypedColumns() throws Exception {
        RecordResult r = new RecordResult(sampleRows());
        assertEquals(2, r.getSize());
        assertArrayEquals(new int[] { 1, 2 }, r.getInt("id"));
        assertArrayEquals(new String[] { "Alice", "Bob" }, r.getString("name"));
        assertArrayEquals(new double[] { 1.5, 2.5 }, r.getDouble("score"), 1e-9);
        assertArrayEquals(new long[] { 100L, 200L }, r.getLong("big"));
        assertArrayEquals(new boolean[] { true, false }, r.getBoolean("flag"));
    }

    @Test
    void firstAccessorsReturnFirstRow() throws Exception {
        RecordResult r = new RecordResult(sampleRows());
        assertEquals(1, r.getFirstInt("id"));
        assertEquals("Alice", r.getFirstString("name"));
        assertTrue(r.getFirstBoolean("flag"));
    }

    @Test
    void jsonPathExtractsNestedValues() throws Exception {
        RecordResult r = new RecordResult(sampleRows());
        assertArrayEquals(new int[] { 7, 8 }, r.getInt("data>x"));
        assertEquals("hi", r.getFirstString("data>label"));
    }

    @Test
    void enumColumnParses() throws Exception {
        RecordResult r = new RecordResult(singleColumn("color", Types.VARCHAR, "RED"));
        assertEquals(Color.RED, r.getFirstEnum(Color.class, "color"));
    }

    @Test
    void unknownColumnThrows() throws Exception {
        RecordResult r = new RecordResult(sampleRows());
        assertThrows(IllegalArgumentException.class, () -> r.getInt("does_not_exist"));
    }

    @Test
    void nullValueIsStrictButNullableAndDefaultVariantsCope() throws Exception {
        RecordResult r = new RecordResult(singleColumn("amount", Types.INTEGER, null));
        assertThrows(IllegalStateException.class, () -> r.getFirstInt("amount"));
        assertEquals(null, r.getFirstIntOrNull("amount"));
        assertArrayEquals(new int[] { 42 }, r.getIntOrDefault("amount", 42));
    }

    @Test
    void iterationVisitsEveryRow() throws Exception {
        RecordResult r = new RecordResult(sampleRows());
        int count = 0;
        while (r.next()) {
            assertNotNull(r.getCurrentString("name"));
            count++;
        }
        assertEquals(2, count);
    }
}
