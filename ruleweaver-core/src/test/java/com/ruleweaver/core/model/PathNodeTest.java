package com.ruleweaver.core.model;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("PathNode")
class PathNodeTest {

    @Test
    @DisplayName("creates path node with dot-separated path")
    void createsPathNode() {
        PathNode node = new PathNode("material.type");
        assertEquals("material.type", node.path());
    }

    @Test
    @DisplayName("creates path node with simple field name")
    void createsSimplePathNode() {
        PathNode node = new PathNode("quantity");
        assertEquals("quantity", node.path());
    }

    @Test
    @DisplayName("equal paths are equal")
    void equalPaths() {
        PathNode a = new PathNode("material.type");
        PathNode b = new PathNode("material.type");
        assertEquals(a, b);
        assertEquals(a.hashCode(), b.hashCode());
    }

    @Test
    @DisplayName("different paths are not equal")
    void differentPaths() {
        PathNode a = new PathNode("material.type");
        PathNode b = new PathNode("material.code");
        assertNotEquals(a, b);
    }

    @Test
    @DisplayName("is an ExpressionNode")
    void isExpressionNode() {
        ExpressionNode node = new PathNode("field");
        assertInstanceOf(ExpressionNode.class, node);
    }
}
