package com.ruleweaver.core.model;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("RuleType enum")
class RuleTypeTest {

    @Test
    @DisplayName("has exactly two values: SET and ASSERT")
    void hasTwoValues() {
        RuleNode.RuleType[] values = RuleNode.RuleType.values();
        assertEquals(2, values.length);
    }

    @Test
    @DisplayName("contains SET")
    void containsSet() {
        assertEquals("SET", RuleNode.RuleType.SET.name());
    }

    @Test
    @DisplayName("contains ASSERT")
    void containsAssert() {
        assertEquals("ASSERT", RuleNode.RuleType.ASSERT.name());
    }

    @Test
    @DisplayName("valueOf returns correct enum")
    void valueOfReturnsCorrectEnum() {
        assertEquals(RuleNode.RuleType.SET, RuleNode.RuleType.valueOf("SET"));
        assertEquals(RuleNode.RuleType.ASSERT, RuleNode.RuleType.valueOf("ASSERT"));
    }
}
