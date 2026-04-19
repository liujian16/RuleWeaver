package com.ruleweaver.core.model;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("FunctionCallNode")
class FunctionCallNodeTest {

    @Nested
    @DisplayName("construction")
    class Construction {

        @Test
        @DisplayName("creates function call with name and arguments")
        void createsFunctionCall() {
            FunctionCallNode node = new FunctionCallNode("SUM", List.of(
                    new PathNode("items.quantity")
            ));
            assertEquals("SUM", node.name());
            assertEquals(1, node.arguments().size());
        }

        @Test
        @DisplayName("creates function call with multiple arguments")
        void createsMultiArgFunctionCall() {
            FunctionCallNode node = new FunctionCallNode("COALESCE", List.of(
                    new PathNode("a"),
                    new LiteralNode("default", LiteralNode.LiteralType.STRING)
            ));
            assertEquals("COALESCE", node.name());
            assertEquals(2, node.arguments().size());
        }

        @Test
        @DisplayName("creates function call with no arguments")
        void createsZeroArgFunctionCall() {
            FunctionCallNode node = new FunctionCallNode("NOW", List.of());
            assertEquals("NOW", node.name());
            assertTrue(node.arguments().isEmpty());
        }
    }

    @Nested
    @DisplayName("equality")
    class Equality {

        @Test
        @DisplayName("equal function calls are equal")
        void equalFunctionCalls() {
            FunctionCallNode a = new FunctionCallNode("SUM", List.of(new PathNode("x")));
            FunctionCallNode b = new FunctionCallNode("SUM", List.of(new PathNode("x")));
            assertEquals(a, b);
        }

        @Test
        @DisplayName("different function names are not equal")
        void differentNames() {
            FunctionCallNode a = new FunctionCallNode("SUM", List.of(new PathNode("x")));
            FunctionCallNode b = new FunctionCallNode("AVG", List.of(new PathNode("x")));
            assertNotEquals(a, b);
        }
    }

    @Test
    @DisplayName("is an ExpressionNode")
    void isExpressionNode() {
        ExpressionNode node = new FunctionCallNode("LEN", List.of(new PathNode("name")));
        assertInstanceOf(ExpressionNode.class, node);
    }
}
