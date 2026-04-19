package com.ruleweaver.core.function;

import com.ruleweaver.core.context.RuleContext;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Collections;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class LookupFunctionTest {

    @Test
    @DisplayName("should throw UnsupportedOperationException")
    void shouldThrowUnsupportedOperationException() {
        LookupFunction lookup = new LookupFunction();
        RuleContext ctx = RuleContext.of(Map.of());

        UnsupportedOperationException ex = assertThrows(
                UnsupportedOperationException.class,
                () -> lookup.apply(Collections.emptyList(), ctx)
        );
        assertTrue(ex.getMessage().contains("LOOKUP"));
    }
}
