package com.xsoftwareforge.xforgesql.table;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.LinkedHashMap;
import java.util.Map;

import org.junit.jupiter.api.Test;

/**
 * Tests for the structured, fully-parameterized API that bypasses the
 * "col:value;" DSL. The key property is that values may contain ';' and ':'
 * (which the legacy DSL cannot represent) and identifiers are backtick-quoted.
 */
class MySQLTableStructuredApiTest {

    private static Map<String, Object> ordered(Object... kv) {
        Map<String, Object> m = new LinkedHashMap<>();
        for (int i = 0; i < kv.length; i += 2) {
            m.put((String) kv[i], kv[i + 1]);
        }
        return m;
    }

    @Test
    void insertValuesBuildsParameterizedQueryAndKeepsSeparatorChars() {
        InsertQuery q = new MySQLTable("users").insertValues(ordered("name", "Alice", "note", "a;b:c"));
        assertEquals("INSERT INTO `users` (`name`, `note`) VALUES (?, ?)", q.getQuery());
        assertArrayEquals(new Object[] { "Alice", "a;b:c" }, q.getValues());
    }

    @Test
    void insertUpdateValuesDuplicatesValuesForUpdateClause() {
        InsertQuery q = new MySQLTable("users").insertUpdateValues(ordered("id", 1, "name", "Bob"));
        assertEquals(
                "INSERT INTO `users` (`id`, `name`) VALUES (?, ?) ON DUPLICATE KEY UPDATE `id`=?, `name`=?",
                q.getQuery());
        assertArrayEquals(new Object[] { 1, "Bob", 1, "Bob" }, q.getValues());
    }

    @Test
    void updateValuesAppendsWhereAndOrdersValues() {
        InsertQuery q = new MySQLTable("users").updateValues(ordered("name", "Eve"), ordered("id", 7));
        assertEquals("UPDATE `users` SET `name`=? WHERE `id`=?", q.getQuery());
        assertArrayEquals(new Object[] { "Eve", 7 }, q.getValues());
    }

    @Test
    void updateValuesWithoutWhereUpdatesAllRows() {
        InsertQuery q = new MySQLTable("users").updateValues(ordered("name", "Eve"), null);
        assertEquals("UPDATE `users` SET `name`=?", q.getQuery());
        assertArrayEquals(new Object[] { "Eve" }, q.getValues());
    }

    @Test
    void getWhereBuildsSelectWithAndConditions() {
        ResultQuery q = new MySQLTable("users").getWhere(ordered("a", 1, "b", 2));
        assertEquals("SELECT * FROM `users` WHERE `a`=? AND `b`=?", q.getQuery());
    }

    @Test
    void getWhereWithEmptyMapSelectsAll() {
        ResultQuery q = new MySQLTable("users").getWhere(new LinkedHashMap<>());
        assertEquals("SELECT * FROM `users`", q.getQuery());
    }

    @Test
    void deleteWhereRejectsEmptyMap() {
        MySQLTable table = new MySQLTable("users");
        assertThrows(IllegalArgumentException.class, () -> table.deleteWhere(new LinkedHashMap<>()));
    }

    @Test
    void identifierQuotingEscapesEmbeddedBacktick() {
        InsertQuery q = new MySQLTable("users").insertValues(ordered("we`ird", "x"));
        assertEquals("INSERT INTO `users` (`we``ird`) VALUES (?)", q.getQuery());
        assertArrayEquals(new Object[] { "x" }, q.getValues());
    }
}
