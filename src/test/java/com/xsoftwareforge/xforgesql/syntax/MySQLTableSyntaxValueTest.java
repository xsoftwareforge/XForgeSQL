package com.xsoftwareforge.xforgesql.syntax;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/**
 * Regression tests for the boolean-literal handling in the value/where DSL.
 * The previous implementation ran a blind {@code String.replace("true","1")}
 * over the whole joined string, corrupting any token that merely contained
 * "true"/"false" as a substring.
 */
class MySQLTableSyntaxValueTest {

    @Test
    void getEscapedValuesConvertsBooleanLiteralsExactly() {
        Object[] values = MySQLTableSyntax.getEscapedValues("active:true;verified:false");
        assertArrayEquals(new Object[] { "1", "0" }, values);
    }

    @Test
    void getEscapedValuesDoesNotCorruptValuesContainingTrueOrFalse() {
        // "construe" ends with "true"; "falsehood" starts with "false"
        Object[] values = MySQLTableSyntax.getEscapedValues("verb:construe;claim:falsehood");
        assertArrayEquals(new Object[] { "construe", "falsehood" }, values);
    }

    @Test
    void getEscapedKeyValueListDoesNotCorruptColumnNames() {
        // column name "istrue" contains "true" and must survive unchanged
        String fragment = MySQLTableSyntax.getEscapedKeyValueList("istrue:1", ", ");
        assertEquals("istrue=?", fragment);
    }
}
