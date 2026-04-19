package com.ruleweaver.core.model;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("BinaryOpNode")
class BinaryOpNodeTest {

    @Nested
    @DisplayName("construction")
    class Construction {

        @Test
        @DisplayName("creates comparison node with = operator")
        void createsEqualsNode() {
            BinaryOpNode node = new BinaryOpNode(
                    new PathNode("material.type"),
                    "=",
                    new LiteralNode("RAW", LiteralNode.LiteralType.STRING)
            );
            assertInstanceOf(PathNode.class, node.left());
            assertEquals("=", node.operator());
            assertInstanceOf(LiteralNode.class, node.right());
        }

        @Test
        @DisplayName("creates AND logic node")
        void createsAndNode() {
            BinaryOpNode left = new BinaryOpNode(
                    new PathNode("a"), ">", new LiteralNode(0, LiteralNode.LiteralType.NUMBER)
            );
            BinaryOpNode right = new BinaryOpNode(
                    new PathNode("b"), "<", new LiteralNode(100, LiteralNode.LiteralType.NUMBER)
            );
            BinaryOpNode and = new BinaryOpNode(left, "AND", right);
            assertEquals("AND", and.operator());
        }

        @Test
        @DisplayName("creates OR logic node")
        void createsOrNode() {
            BinaryOpNode or = new BinaryOpNode(
                    new PathNode("a"), "OR", new PathNode("b")
            );
            assertEquals("OR", or.operator());
        }

        @Test
        @DisplayName("supports all comparison operators")
        void supportsAllComparisonOperators() {
            String[] ops = {"=", "!=", ">", "<", ">=", "<="};
            for (String op : ops) {
                BinaryOpNode node = new BinaryOpNode(
                        new PathNode("x"), op, new LiteralNode(1, LiteralNode.LiteralType.NUMBER)
                );
                assertEquals(op, node.operator());
            }
        }
    }

    @Nested
    @DisplayName("equality")
    class Equality {

        @Test
        @DisplayName("equal binary op nodes are equal")
        void equalBinaryOps() {
            BinaryOpNode a = new BinaryOpNode(new PathNode("x"), "=", new LiteralNode(1, LiteralNode.LiteralType.NUMBER));
            BinaryOpNode b = new BinaryOpNode(new PathNode("x"), "=", new LiteralNode(1, LiteralNode.LiteralType.NUMBER));
            assertEquals(a, b);
        }

        @Test
        @DisplayName("different operators are not equal")
        void differentOperators() {
            BinaryOpNode a = new BinaryOpNode(new PathNode("x"), "=", new LiteralNode(1, LiteralNode.LiteralType.NUMBER));
            BinaryOpNode b = new BinaryOpNode(new PathNode("x"), "!=", new LiteralNode(1, LiteralNode.LiteralType.NUMBER));
            assertNotEquals(a, b);
        }
    }

    @Test
    @DisplayName("is an ExpressionNode")
    void isExpressionNode() {
        ExpressionNode node = new BinaryOpNode(new PathNode("a"), "=", new PathNode("b"));
        assertInstanceOf(ExpressionNode.class, node);
    }
}
