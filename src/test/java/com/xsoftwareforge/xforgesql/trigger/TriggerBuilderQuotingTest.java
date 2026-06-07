package com.xsoftwareforge.xforgesql.trigger;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class TriggerBuilderQuotingTest {

    @Test
    void buildQueryQuotesTriggerAndTableNames() {
        TriggerBuilder b = new TriggerBuilder("t", "users", TriggerTime.BEFORE, TriggerEvent.INSERT);
        b.addStatement("SET @x = 1");
        assertEquals(
                "CREATE TRIGGER `t` BEFORE INSERT ON `users` FOR EACH ROW BEGIN SET @x = 1; END;",
                b.buildQuery());
    }
}
