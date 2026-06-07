package com.xsoftwareforge.xforgesql.utils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

class SerializerTest {

    @Test
    void roundTripsWithDefaultFilter() {
        String hex = Serializer.serialize("hello");
        assertEquals("hello", Serializer.deserialize(hex));
    }

    @Test
    void rejectsClassesOutsideConfiguredAllowlist() {
        String hex = Serializer.serialize(new ArrayList<>(List.of("x")));
        String previous = ConfigValues.DESERIALIZATION_FILTER_PATTERN;
        try {
            // Allow only java.lang.* and reject everything else -> java.util.ArrayList is blocked.
            ConfigValues.DESERIALIZATION_FILTER_PATTERN = "java.lang.*;!*";
            assertNull(Serializer.deserialize(hex));
        } finally {
            ConfigValues.DESERIALIZATION_FILTER_PATTERN = previous;
        }
    }

    @Test
    void allowsClassesInsideConfiguredAllowlist() {
        String hex = Serializer.serialize(new ArrayList<>(List.of("x")));
        String previous = ConfigValues.DESERIALIZATION_FILTER_PATTERN;
        try {
            ConfigValues.DESERIALIZATION_FILTER_PATTERN = "java.util.*;java.lang.*;!*";
            Object result = Serializer.deserialize(hex);
            assertEquals(List.of("x"), result);
        } finally {
            ConfigValues.DESERIALIZATION_FILTER_PATTERN = previous;
        }
    }
}
