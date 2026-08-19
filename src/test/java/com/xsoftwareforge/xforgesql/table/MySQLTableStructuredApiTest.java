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

    @Test
    void tableAndDatabaseTargetEscapesEmbeddedBacktick() {
        InsertQuery q = new MySQLTable("we`ird", "d`b").insertValues(ordered("col", "x"));
        assertEquals("INSERT INTO `d``b`.`we``ird` (`col`) VALUES (?)", q.getQuery());
    }

    // --- relative assignments ---

    @Test
    void relativeAssignmentReferencesStoredValueAndBindsOperandOnce() {
        InsertQuery q = new MySQLTable("wallets")
                .updateValues(ordered("points", Assignment.increment(5)), ordered("id", 7));
        assertEquals("UPDATE `wallets` SET `points` = `points` + ? WHERE `id`=?", q.getQuery());
        assertArrayEquals(new Object[] { 5, 7 }, q.getValues());
    }

    @Test
    void decrementRendersMinusWithPositiveOperand() {
        InsertQuery q = new MySQLTable("wallets").updateValues(ordered("points", Assignment.decrement(5)), null);
        assertEquals("UPDATE `wallets` SET `points` = `points` - ?", q.getQuery());
        assertArrayEquals(new Object[] { 5 }, q.getValues());
    }

    @Test
    void mixedPlainAndRelativeAssignmentsKeepRenderedParameterOrder() {
        InsertQuery q = new MySQLTable("wallets").updateValues(
                ordered("points", Assignment.increment(5), "note", "bonus", "spent", Assignment.decrement(2)), null);
        assertEquals("UPDATE `wallets` SET `points` = `points` + ?, `note`=?, `spent` = `spent` - ?", q.getQuery());
        assertArrayEquals(new Object[] { 5, "bonus", 2 }, q.getValues());
    }

    @Test
    void relativeAssignmentQuotesIdentifierOnBothSides() {
        InsertQuery q = new MySQLTable("wallets").updateValues(ordered("we`ird", Assignment.increment(1)), null);
        assertEquals("UPDATE `wallets` SET `we``ird` = `we``ird` + ?", q.getQuery());
        assertArrayEquals(new Object[] { 1 }, q.getValues());
    }

    @Test
    void insertValuesRejectAssignmentsAndConditions() {
        MySQLTable table = new MySQLTable("wallets");
        assertThrows(IllegalArgumentException.class,
                () -> table.insertValues(ordered("points", Assignment.increment(1))));
        assertThrows(IllegalArgumentException.class,
                () -> table.insertUpdateValues(ordered("id", 1, "points", Assignment.increment(1))));
        assertThrows(IllegalArgumentException.class,
                () -> table.insertValues(ordered("points", Condition.atLeast(1))));
    }

    // --- comparison conditions ---

    @Test
    void eachComparisonOperatorRendersItsSymbol() {
        MySQLTable table = new MySQLTable("wallets");
        assertEquals("SELECT * FROM `wallets` WHERE `p` >= ?", table.getWhere(ordered("p", Condition.atLeast(1))).getQuery());
        assertEquals("SELECT * FROM `wallets` WHERE `p` <= ?", table.getWhere(ordered("p", Condition.atMost(1))).getQuery());
        assertEquals("SELECT * FROM `wallets` WHERE `p` > ?", table.getWhere(ordered("p", Condition.greaterThan(1))).getQuery());
        assertEquals("SELECT * FROM `wallets` WHERE `p` < ?", table.getWhere(ordered("p", Condition.lessThan(1))).getQuery());
        assertEquals("SELECT * FROM `wallets` WHERE `p` != ?", table.getWhere(ordered("p", Condition.notEqual(1))).getQuery());
    }

    @Test
    void conditionsAndJoinInMapOrderWithMatchingParameters() {
        InsertQuery q = new MySQLTable("wallets").updateValues(
                ordered("points", Assignment.decrement(10)),
                ordered("id", 7, "points", Condition.atLeast(10), "locked", Condition.notEqual(true)));
        assertEquals("UPDATE `wallets` SET `points` = `points` - ? WHERE `id`=? AND `points` >= ? AND `locked` != ?",
                q.getQuery());
        assertArrayEquals(new Object[] { 10, 7, 10, true }, q.getValues());
    }

    @Test
    void conditionsWorkInDeleteWhereToo() {
        InsertQuery q = new MySQLTable("wallets").deleteWhere(ordered("points", Condition.lessThan(0), "id", 7));
        assertEquals("DELETE FROM `wallets` WHERE `points` < ? AND `id`=?", q.getQuery());
        assertArrayEquals(new Object[] { 0, 7 }, q.getValues());
    }

    @Test
    void assignmentAndConditionAreNotInterchangeable() {
        MySQLTable table = new MySQLTable("wallets");
        assertThrows(IllegalArgumentException.class,
                () -> table.updateValues(ordered("points", Condition.atLeast(1)), null));
        assertThrows(IllegalArgumentException.class,
                () -> table.updateValues(ordered("points", 1), ordered("points", Assignment.increment(1))));
        assertThrows(IllegalArgumentException.class,
                () -> table.getWhere(ordered("points", Assignment.increment(1))));
        assertThrows(IllegalArgumentException.class,
                () -> table.deleteWhere(ordered("points", Assignment.increment(1))));
    }
}
