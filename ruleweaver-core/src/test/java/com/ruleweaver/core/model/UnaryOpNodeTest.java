package com.ruleweaver.core.model;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("UnaryOpNode")
class UnaryOpNodeTest {

    @Nested
    @DisplayName("construction")
    class Construction {

        @Test
        @DisplayName("creates NOT node")
        void createsNotNode() {
            UnaryOpNode node = new UnaryOpNode("NOT", new PathNode("flag"));
            assertEquals("NOT", node.operator());
            assertInstanceOf(PathNode.class, node.operand());
        }

        @Test
        @DisplayName("creates IS_EMPTY node")
        void createsIsEmptyNode() {
            UnaryOpNode node = new UnaryOpNode("IS_EMPTY", new PathNode("name"));
            assertEquals("IS_EMPTY", node.operator());
        }

        @Test
        @DisplayName("creates IS_NOT_EMPTY node")
        void createsIsNotEmptyNode() {
            UnaryOpNode node = new UnaryOpNode("IS_NOT_EMPTY", new PathNode("name"));
            assertEquals("IS_NOT_EMPTY", node.operator());
        }
    }

    @Nested
    @DisplayName("equality")
    class Equality {

        @Test
        @DisplayName("equal unary nodes are equal")
        void equalUnaryNodes() {
            UnaryOpNode a = new UnaryOpNode("NOT", new PathNode("x"));
            UnaryOpNode b = new UnaryOpNode("NOT", new PathNode("x"));
            assertEquals(a, b);
        }

        @Test
        @DisplayName("different operators are not equal")
        void differentOperators() {
            UnaryOpNode a = new UnaryOpNode("IS_EMPTY", new PathNode("x"));
            UnaryOpNode b = new UnaryOpNode("IS_NOT_EMPTY", new PathNode("x"));
            assertNotEquals(a, b);
        }
    }

    @Test
    @DisplayName("is an ExpressionNode")
    void isExpressionNode() {
        ExpressionNode node = new UnaryOpNode("NOT", new PathNode("field"));
        assertInstanceOf(ExpressionNode.class, node);
    }
}
