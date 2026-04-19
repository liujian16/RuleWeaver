package com.ruleweaver.core.model;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("LiteralNode")
class LiteralNodeTest {

    @Nested
    @DisplayName("construction")
    class Construction {

        @Test
        @DisplayName("creates STRING literal")
        void createsStringLiteral() {
            LiteralNode node = new LiteralNode("hello", LiteralNode.LiteralType.STRING);
            assertEquals("hello", node.value());
            assertEquals(LiteralNode.LiteralType.STRING, node.type());
        }

        @Test
        @DisplayName("creates NUMBER literal")
        void createsNumberLiteral() {
            LiteralNode node = new LiteralNode(42, LiteralNode.LiteralType.NUMBER);
            assertEquals(42, node.value());
            assertEquals(LiteralNode.LiteralType.NUMBER, node.type());
        }

        @Test
        @DisplayName("creates BOOLEAN literal")
        void createsBooleanLiteral() {
            LiteralNode node = new LiteralNode(true, LiteralNode.LiteralType.BOOLEAN);
            assertEquals(true, node.value());
            assertEquals(LiteralNode.LiteralType.BOOLEAN, node.type());
        }

        @Test
        @DisplayName("creates NULL literal")
        void createsNullLiteral() {
            LiteralNode node = new LiteralNode(null, LiteralNode.LiteralType.NULL);
            assertNull(node.value());
            assertEquals(LiteralNode.LiteralType.NULL, node.type());
        }

        @Test
        @DisplayName("creates NUMBER literal with double value")
        void createsDoubleLiteral() {
            LiteralNode node = new LiteralNode(3.14, LiteralNode.LiteralType.NUMBER);
            assertEquals(3.14, node.value());
        }
    }

    @Nested
    @DisplayName("equality")
    class Equality {

        @Test
        @DisplayName("equal string literals are equal")
        void equalStringLiterals() {
            LiteralNode a = new LiteralNode("test", LiteralNode.LiteralType.STRING);
            LiteralNode b = new LiteralNode("test", LiteralNode.LiteralType.STRING);
            assertEquals(a, b);
            assertEquals(a.hashCode(), b.hashCode());
        }

        @Test
        @DisplayName("different type literals are not equal")
        void differentTypeLiterals() {
            LiteralNode a = new LiteralNode("42", LiteralNode.LiteralType.STRING);
            LiteralNode b = new LiteralNode(42, LiteralNode.LiteralType.NUMBER);
            assertNotEquals(a, b);
        }

        @Test
        @DisplayName("different value literals are not equal")
        void differentValueLiterals() {
            LiteralNode a = new LiteralNode("foo", LiteralNode.LiteralType.STRING);
            LiteralNode b = new LiteralNode("bar", LiteralNode.LiteralType.STRING);
            assertNotEquals(a, b);
        }
    }

    @Test
    @DisplayName("is an ExpressionNode")
    void isExpressionNode() {
        ExpressionNode node = new LiteralNode("value", LiteralNode.LiteralType.STRING);
        assertInstanceOf(ExpressionNode.class, node);
    }
}
