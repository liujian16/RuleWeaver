package com.ruleweaver.core.model;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("CaseNode")
class CaseNodeTest {

    @Nested
    @DisplayName("construction")
    class Construction {

        @Test
        @DisplayName("creates CASE with WHEN clauses and ELSE")
        void createsCaseWithElse() {
            CaseNode.CaseWhenClause when1 = new CaseNode.CaseWhenClause(
                    new BinaryOpNode(new PathNode("status"), "=", new LiteralNode("A", LiteralNode.LiteralType.STRING)),
                    new LiteralNode("Active", LiteralNode.LiteralType.STRING)
            );
            CaseNode.CaseWhenClause when2 = new CaseNode.CaseWhenClause(
                    new BinaryOpNode(new PathNode("status"), "=", new LiteralNode("I", LiteralNode.LiteralType.STRING)),
                    new LiteralNode("Inactive", LiteralNode.LiteralType.STRING)
            );
            CaseNode node = new CaseNode(
                    List.of(when1, when2),
                    Optional.of(new LiteralNode("Unknown", LiteralNode.LiteralType.STRING))
            );

            assertEquals(2, node.whens().size());
            assertTrue(node.elseValue().isPresent());
            assertEquals("Unknown", ((LiteralNode) node.elseValue().get()).value());
        }

        @Test
        @DisplayName("creates CASE without ELSE")
        void createsCaseWithoutElse() {
            CaseNode.CaseWhenClause when = new CaseNode.CaseWhenClause(
                    new BinaryOpNode(new PathNode("x"), ">", new LiteralNode(0, LiteralNode.LiteralType.NUMBER)),
                    new LiteralNode("positive", LiteralNode.LiteralType.STRING)
            );
            CaseNode node = new CaseNode(List.of(when), Optional.empty());

            assertEquals(1, node.whens().size());
            assertTrue(node.elseValue().isEmpty());
        }

        @Test
        @DisplayName("creates CASE with single WHEN clause")
        void createsCaseWithSingleWhen() {
            CaseNode.CaseWhenClause when = new CaseNode.CaseWhenClause(
                    new PathNode("flag"),
                    new LiteralNode(true, LiteralNode.LiteralType.BOOLEAN)
            );
            CaseNode node = new CaseNode(List.of(when), Optional.empty());
            assertFalse(node.whens().isEmpty());
        }
    }

    @Nested
    @DisplayName("CaseWhenClause")
    class CaseWhenClauseTest {

        @Test
        @DisplayName("exposes condition and value")
        void exposesConditionAndValue() {
            ExpressionNode condition = new BinaryOpNode(
                    new PathNode("type"), "=", new LiteralNode("A", LiteralNode.LiteralType.STRING)
            );
            ExpressionNode value = new LiteralNode("Type A", LiteralNode.LiteralType.STRING);
            CaseNode.CaseWhenClause clause = new CaseNode.CaseWhenClause(condition, value);

            assertEquals(condition, clause.condition());
            assertEquals(value, clause.value());
        }

        @Test
        @DisplayName("equal clauses are equal")
        void equalClauses() {
            CaseNode.CaseWhenClause a = new CaseNode.CaseWhenClause(
                    new PathNode("x"), new LiteralNode(1, LiteralNode.LiteralType.NUMBER)
            );
            CaseNode.CaseWhenClause b = new CaseNode.CaseWhenClause(
                    new PathNode("x"), new LiteralNode(1, LiteralNode.LiteralType.NUMBER)
            );
            assertEquals(a, b);
        }
    }

    @Nested
    @DisplayName("equality")
    class Equality {

        @Test
        @DisplayName("equal case nodes are equal")
        void equalCaseNodes() {
            CaseNode a = new CaseNode(
                    List.of(new CaseNode.CaseWhenClause(new PathNode("x"), new LiteralNode(1, LiteralNode.LiteralType.NUMBER))),
                    Optional.empty()
            );
            CaseNode b = new CaseNode(
                    List.of(new CaseNode.CaseWhenClause(new PathNode("x"), new LiteralNode(1, LiteralNode.LiteralType.NUMBER))),
                    Optional.empty()
            );
            assertEquals(a, b);
        }

        @Test
        @DisplayName("case nodes with different ELSE are not equal")
        void differentElse() {
            CaseNode a = new CaseNode(
                    List.of(new CaseNode.CaseWhenClause(new PathNode("x"), new LiteralNode(1, LiteralNode.LiteralType.NUMBER))),
                    Optional.of(new LiteralNode("yes", LiteralNode.LiteralType.STRING))
            );
            CaseNode b = new CaseNode(
                    List.of(new CaseNode.CaseWhenClause(new PathNode("x"), new LiteralNode(1, LiteralNode.LiteralType.NUMBER))),
                    Optional.empty()
            );
            assertNotEquals(a, b);
        }
    }

    @Test
    @DisplayName("is an ExpressionNode")
    void isExpressionNode() {
        ExpressionNode node = new CaseNode(
                List.of(new CaseNode.CaseWhenClause(new PathNode("x"), new LiteralNode(1, LiteralNode.LiteralType.NUMBER))),
                Optional.empty()
        );
        assertInstanceOf(ExpressionNode.class, node);
    }
}
