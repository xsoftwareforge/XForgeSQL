package com.xsoftwareforge.xforgesql.syntax;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

/**
 * Covers the core string generation of the value DSL (table target is quoted,
 * values are parameterized as '?').
 */
class MySQLTableSyntaxDslTest {

    private final MySQLTableSyntax s = new MySQLTableSyntax("users");

    @Test
    void insertBuildsParameterizedColumnList() {
        assertEquals("INSERT INTO `users` (name, age) VALUES (?, ?)", s.insert("name:Alice;age:30"));
    }

    @Test
    void insertIgnoreBuildsIgnoreStatement() {
        assertEquals("INSERT IGNORE INTO `users` (name) VALUES (?)", s.insertIgnore("name:Alice"));
    }

    @Test
    void insertUpdateAppendsOnDuplicateKey() {
        assertEquals("INSERT INTO `users` (name) VALUES (?) ON DUPLICATE KEY UPDATE name=?",
                s.insertUpdate("name:Alice"));
    }

    @Test
    void updateBuildsSetAndWhere() {
        assertEquals("UPDATE `users` SET name=? WHERE id=?", s.update("name:Bob", "id:5"));
    }

    @Test
    void updateWithoutWhereOmitsWhereClause() {
        assertEquals("UPDATE `users` SET name=?", s.update("name:Bob", ""));
    }

    @Test
    void deleteBuildsWhere() {
        assertEquals("DELETE FROM `users` WHERE id=?", s.delete("id:5"));
    }

    @Test
    void deleteAllAndGetAllAndTruncateAndDrop() {
        assertEquals("DELETE FROM `users`", s.deleteAll());
        assertEquals("SELECT * FROM `users`", s.get());
        assertEquals("TRUNCATE `users`", s.truncate());
        assertEquals("DROP TABLE IF EXISTS `users`", s.drop());
    }

    @Test
    void getWithWhereBuildsSelect() {
        // Note: an empty join clause leaves a double space - documents current behavior.
        assertEquals("SELECT * FROM `users`  WHERE id=?", s.get("id:5"));
    }

    @Test
    void escapedValuesExtractsValuePartsInOrder() {
        assertArrayEquals(new Object[] { "Alice", "30" }, MySQLTableSyntax.getEscapedValues("name:Alice;age:30"));
    }

    @Test
    void keyValueListEmitsNewReferenceWithoutPlaceholder() {
        assertEquals("a=NEW.col", MySQLTableSyntax.getEscapedKeyValueList("a:NEW.col", ", "));
    }

    @Test
    void escapedValuesSkipsOldNewReferences() {
        assertArrayEquals(new Object[] { "5" }, MySQLTableSyntax.getEscapedValues("a:NEW.col;b:5"));
    }

    @Test
    void insertRejectsMalformedSyntax() {
        assertThrows(IllegalArgumentException.class, () -> s.insert("noColon"));
    }
}
