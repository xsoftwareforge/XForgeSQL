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

    @Test
    void encodedValueSurvivesSemicolonAndBindsAsPlainText() {
        // a forum post ending in a ";-)" smiley used to blow up insertUpdate()
        String text = "Hat sich erledigt, hab welche bekommen ;-)";
        String raw = "content:" + MySQLTableSyntax.encodeValue(text) + ";id:7";

        assertEquals("content, id", MySQLTableSyntax.getEscapedKeys(raw, ", "));
        assertArrayEquals(new Object[] { text, "7" }, MySQLTableSyntax.getEscapedValues(raw));
    }

    @Test
    void encodeValueLeavesOrdinaryValuesUntouched() {
        assertEquals("plain text: with a colon", MySQLTableSyntax.encodeValue("plain text: with a colon"));
    }

    @Test
    void encodedValueCannotInjectAnExtraColumn() {
        // without encoding, the text after ';' would become an unquoted column name
        String raw = "content:" + MySQLTableSyntax.encodeValue("hi;evil) VALUES (1) -- :x") + ";id:7";
        assertEquals("content, id", MySQLTableSyntax.getEscapedKeys(raw, ", "));
    }

    @Test
    void jsonSubKeyValueWithSemicolonBindsAsOneParameter() {
        // toJSONString() reintroduces the ';' — it must not be shredded by the value split
        String raw = "meta>k:" + MySQLTableSyntax.encodeValue("a;b");
        assertArrayEquals(new Object[] { "{\"k\":\"a;b\"}" }, MySQLTableSyntax.getEscapedValues(raw));
        assertEquals(" meta=?", MySQLTableSyntax.getEscapedKeyValueList(raw, ", "));
    }

    @Test
    void mixedRegularAndJsonEntriesKeepPlaceholdersAndValuesAligned() {
        String raw = "a:1;meta>k:v";
        assertArrayEquals(new Object[] { "1", "{\"k\":\"v\"}" }, MySQLTableSyntax.getEscapedValues(raw));
        assertEquals("a=?, meta=?", MySQLTableSyntax.getEscapedKeyValueList(raw, ", "));
    }
}
