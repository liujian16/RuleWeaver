package com.ruleweaver.core.model;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("ScopeNode")
class ScopeNodeTest {

    @Test
    @DisplayName("creates scope with path and forEach false")
    void createsScopeWithoutForEach() {
        ScopeNode node = new ScopeNode("items", false);
        assertEquals("items", node.path());
        assertFalse(node.forEach());
    }

    @Test
    @DisplayName("creates scope with path and forEach true")
    void createsScopeWithForEach() {
        ScopeNode node = new ScopeNode("items", true);
        assertEquals("items", node.path());
        assertTrue(node.forEach());
    }

    @Test
    @DisplayName("equal scopes are equal")
    void equalScopes() {
        ScopeNode a = new ScopeNode("items", true);
        ScopeNode b = new ScopeNode("items", true);
        assertEquals(a, b);
        assertEquals(a.hashCode(), b.hashCode());
    }

    @Test
    @DisplayName("different forEach values are not equal")
    void differentForEach() {
        ScopeNode a = new ScopeNode("items", true);
        ScopeNode b = new ScopeNode("items", false);
        assertNotEquals(a, b);
    }
}
