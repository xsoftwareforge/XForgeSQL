package de.syranda.spidermysql.syntax;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

import de.syranda.spidermysql.table.MySQLTable;

class MySQLTableSyntaxTest {

    @Test
    void createIndexBuildsNonUniqueIndexQueryWithoutDuplicateKeyword() {
        final MySQLTableSyntax syntax = new MySQLTableSyntax(new MySQLTable("player_transport_ledger"));

        final String query = syntax.createIndex("idx_player_transport_sender_ts", false, "sender_user_id", "timestamp");

        assertEquals(
                "CREATE INDEX idx_player_transport_sender_ts ON player_transport_ledger (sender_user_id, timestamp)",
                query);
    }

    @Test
    void createIndexBuildsUniqueIndexQueryWithUniqueKeyword() {
        final MySQLTableSyntax syntax = new MySQLTableSyntax(new MySQLTable("player_transport_ledger"));

        final String query = syntax.createIndex("uniq_player_transport_event", true, "event_key");

        assertEquals(
                "CREATE UNIQUE INDEX uniq_player_transport_event ON player_transport_ledger (event_key)",
                query);
    }

    @Test
    void showKeysBuildsCompatibleShowKeysQuery() {
        final MySQLTableSyntax syntax = new MySQLTableSyntax(new MySQLTable("fleet_carried_units"));

        final String query = syntax.showKeys();

        assertEquals("SHOW KEYS FROM fleet_carried_units", query);
    }

    @Test
    void updateAcceptsTrailingSemicolonsInSpiderSyntax() {
        final MySQLTableSyntax syntax = new MySQLTableSyntax(new MySQLTable("fleet_carried_units"));

        final String query = syntax.update("profile_id:__legacy__;", "fleet_id:fleet-1;carrier_type_id:type-1;");

        assertEquals(
                "UPDATE fleet_carried_units SET profile_id=? WHERE fleet_id=? AND carrier_type_id=?",
                query);
    }
}
