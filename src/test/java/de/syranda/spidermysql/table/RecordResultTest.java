package de.syranda.spidermysql.table;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.sql.Types;

import javax.sql.rowset.CachedRowSet;
import javax.sql.rowset.RowSetMetaDataImpl;
import javax.sql.rowset.RowSetProvider;

import org.junit.jupiter.api.Test;

import de.syranda.spidermysql.exceptions.QueryNotExecutedException;

class RecordResultTest {

    @Test
    void rejectsNullResultSetWithQueryFailure() {
        assertThrows(QueryNotExecutedException.class, () -> new RecordResult(null));
    }

    @Test
    void readsAllShowKeysRowsWhenColumnNameIsPresent() throws Exception {
        final RowSetMetaDataImpl metaData = new RowSetMetaDataImpl();
        metaData.setColumnCount(3);
        metaData.setColumnName(1, "Key_name");
        metaData.setColumnType(1, Types.VARCHAR);
        metaData.setColumnName(2, "Seq_in_index");
        metaData.setColumnType(2, Types.INTEGER);
        metaData.setColumnName(3, "Column_name");
        metaData.setColumnType(3, Types.VARCHAR);

        final CachedRowSet rowSet = RowSetProvider.newFactory().createCachedRowSet();
        rowSet.setMetaData(metaData);

        rowSet.moveToInsertRow();
        rowSet.updateString(1, "PRIMARY");
        rowSet.updateInt(2, 1);
        rowSet.updateString(3, "fleet_id");
        rowSet.insertRow();

        rowSet.moveToInsertRow();
        rowSet.updateString(1, "PRIMARY");
        rowSet.updateInt(2, 2);
        rowSet.updateString(3, "carrier_type_id");
        rowSet.insertRow();

        rowSet.moveToCurrentRow();
        rowSet.beforeFirst();

        final RecordResult result = new RecordResult(rowSet);

        assertArrayEquals(new String[] { "PRIMARY", "PRIMARY" }, result.getString("Key_name"));
        assertArrayEquals(new int[] { 1, 2 }, result.getInt("Seq_in_index"));
        assertArrayEquals(new String[] { "fleet_id", "carrier_type_id" }, result.getString("Column_name"));
    }
}
