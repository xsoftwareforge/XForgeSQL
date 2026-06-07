package com.xsoftwareforge.xforgesql;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class ConventionFormatterTest {

    @Test
    void camelCaseBecomesSnakeCase() {
        assertEquals("user_name", ConventionFormatter.getMySQLName("userName"));
    }

    @Test
    void lowercaseStaysUnchanged() {
        assertEquals("id", ConventionFormatter.getMySQLName("id"));
    }

    @Test
    void leadingCapitalIsLowercasedWithoutUnderscore() {
        assertEquals("name", ConventionFormatter.getMySQLName("Name"));
    }

    @Test
    void trailingCapitalSegmentGetsSingleUnderscore() {
        assertEquals("user_id", ConventionFormatter.getMySQLName("userId"));
    }
}
