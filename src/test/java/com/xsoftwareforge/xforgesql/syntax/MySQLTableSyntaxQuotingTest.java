package com.xsoftwareforge.xforgesql.syntax;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

import com.xsoftwareforge.xforgesql.builder.ColumnType;
import com.xsoftwareforge.xforgesql.table.MySQLField;
import com.xsoftwareforge.xforgesql.table.MySQLTable;

/**
 * Verifies that identifiers in the legacy DDL path are backtick-quoted, closing
 * identifier-injection while preserving the value DSL's expression features.
 */
class MySQLTableSyntaxQuotingTest {

    private MySQLTableSyntax syntax(String table) {
        return new MySQLTableSyntax(new MySQLTable(table));
    }

    @Test
    void quoteIdentifierWrapsAndEscapesBackticks() {
        assertEquals("`name`", MySQLTableSyntax.quoteIdentifier("name"));
        assertEquals("`a``b`", MySQLTableSyntax.quoteIdentifier("a`b"));
    }

    @Test
    void getTargetQuotesTableAndDatabase() {
        assertEquals("`users`", syntax("users").getTarget());
        assertEquals("`app`.`users`", new MySQLTableSyntax("users", "app").getTarget());
    }

    @Test
    void dropColumnQuotesColumn() {
        assertEquals("ALTER TABLE `users` DROP COLUMN `id`", syntax("users").dropColumn("id"));
    }

    @Test
    void dropColumnNeutralizesInjectionAttempt() {
        // A malicious column name stays a single identifier: the embedded backtick
        // is doubled (escaped) so it cannot close the quote and inject a statement.
        assertEquals("ALTER TABLE `users` DROP COLUMN `id``; DROP TABLE users; --`",
                syntax("users").dropColumn("id`; DROP TABLE users; --"));
    }

    @Test
    void createIndexQuotesNameTargetAndColumns() {
        assertEquals("CREATE INDEX `idx_a` ON `users` (`a`, `b`)",
                syntax("users").createIndex("idx_a", false, "a", "b"));
        assertEquals("CREATE UNIQUE INDEX `uq` ON `users` (`a`)",
                syntax("users").createIndex("uq", true, "a"));
    }

    @Test
    void addFieldEmitsNotNullOnlyWhenNullDisallowed() {
        // allowNull defaults to true -> no NOT NULL
        MySQLField nullable = new MySQLField("a", ColumnType.INT);
        assertEquals("ALTER TABLE `users` ADD COLUMN `a` int(11)", syntax("users").addField(nullable));

        MySQLField notNull = new MySQLField("b", ColumnType.INT).setAllowNull(false);
        assertEquals("ALTER TABLE `users` ADD COLUMN `b` int(11) NOT NULL", syntax("users").addField(notNull));
    }

    @Test
    void createTriggerQuotesNameAndUsesQuotedTarget() {
        assertEquals(
                "CREATE TRIGGER `t` BEFORE INSERT ON `users` FOR EACH ROW SET @x = 1",
                syntax("users").createTrigger("t", "BEFORE", "INSERT", "SET @x = 1"));
    }
}
