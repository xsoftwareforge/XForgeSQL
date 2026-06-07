package com.xsoftwareforge.xforgesql.builder;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.io.Serializable;

import org.junit.jupiter.api.Test;

class ColumnTypeTest {

    static class NotSerializable {
    }

    static class IsSerializable implements Serializable {
        private static final long serialVersionUID = 1L;
    }

    @Test
    void mapsPrimitiveAndWrapperTypes() {
        assertEquals(ColumnType.INT, ColumnType.getType(int.class));
        assertEquals(ColumnType.INT, ColumnType.getType(Integer.class));
        assertEquals(ColumnType.LONG, ColumnType.getType(long.class));
        assertEquals(ColumnType.SHORT, ColumnType.getType(short.class));
        assertEquals(ColumnType.STRING, ColumnType.getType(String.class));
        assertEquals(ColumnType.BOOLEAN, ColumnType.getType(boolean.class));
        assertEquals(ColumnType.DOUBLE, ColumnType.getType(double.class));
        assertEquals(ColumnType.DOUBLE, ColumnType.getType(float.class));
    }

    @Test
    void serializableTypeFallsBackToText() {
        assertEquals(ColumnType.TEXT, ColumnType.getType(IsSerializable.class));
    }

    @Test
    void unknownNonSerializableTypeReturnsNull() {
        assertNull(ColumnType.getType(NotSerializable.class));
    }
}
