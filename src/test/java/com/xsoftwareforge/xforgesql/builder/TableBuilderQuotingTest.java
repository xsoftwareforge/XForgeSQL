package com.xsoftwareforge.xforgesql.builder;

import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.xsoftwareforge.xforgesql.table.MySQLField;

/**
 * Verifies that TableBuilder backtick-quotes (and escapes) identifiers in its
 * CREATE TABLE statement.
 */
class TableBuilderQuotingTest {

    @Test
    void relativeBuildQuotesTableName() {
        TableBuilder b = new TableBuilder("users", "app");
        b.addField(new MySQLField("name", ColumnType.STRING));
        assertTrue(b.buildQuery(true).startsWith("CREATE TABLE IF NOT EXISTS `users` ("),
                b.buildQuery(true));
    }

    @Test
    void absoluteBuildQuotesDatabaseAndTable() {
        TableBuilder b = new TableBuilder("users", "app");
        b.addField(new MySQLField("name", ColumnType.STRING));
        assertTrue(b.buildQuery(false).startsWith("CREATE TABLE IF NOT EXISTS `app`.`users` ("),
                b.buildQuery(false));
    }

    @Test
    void columnNameWithBacktickIsEscaped() {
        TableBuilder b = new TableBuilder("users", "app");
        b.addField(new MySQLField("na`me", ColumnType.STRING));
        assertTrue(b.buildQuery(true).contains("`na``me` varchar(50)"), b.buildQuery(true));
    }
}
