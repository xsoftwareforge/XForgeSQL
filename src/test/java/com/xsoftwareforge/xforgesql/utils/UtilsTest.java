package com.xsoftwareforge.xforgesql.utils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;

class UtilsTest {

    @Test
    void stripsSingleTrailingSemicolon() {
        assertEquals("a:b", Utils.replaceLastSemicolon("a:b;"));
    }

    @Test
    void leavesStringWithoutTrailingSemicolon() {
        assertEquals("a:b", Utils.replaceLastSemicolon("a:b"));
    }

    @Test
    void handlesNull() {
        assertNull(Utils.replaceLastSemicolon(null));
    }

    @Test
    void handlesEmptyString() {
        assertEquals("", Utils.replaceLastSemicolon(""));
    }
}
