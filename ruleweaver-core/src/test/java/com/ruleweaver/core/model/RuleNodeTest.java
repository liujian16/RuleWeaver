package com.ruleweaver.core.model;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("RuleNode")
class RuleNodeTest {

    @Nested
    @DisplayName("construction")
    class Construction {

        @Test
        @DisplayName("creates a SET rule with all fields")
        void createsFullSetRule() {
            RuleNode rule = new RuleNode(
                    "R001", "Set material type", RuleNode.RuleType.SET,
                    new ScopeNode("items", true),
                    new BinaryOpNode(new PathNode("material.code"), "=", new LiteralNode("MAT01", LiteralNode.LiteralType.STRING)),
                    new PathNode("material.type"),
                    new LiteralNode("RAW", LiteralNode.LiteralType.STRING),
                    "Material type mismatch",
                    1,
                    true
            );
            assertEquals("R001", rule.code());
            assertEquals("Set material type", rule.name());
            assertEquals(RuleNode.RuleType.SET, rule.type());
            assertNotNull(rule.scope());
            assertNotNull(rule.condition());
            assertNotNull(rule.target());
            assertNotNull(rule.expression());
            assertEquals("Material type mismatch", rule.errorMessage());
            assertEquals(1, rule.priority());
            assertTrue(rule.enabled());
        }

        @Test
        @DisplayName("creates a minimal ASSERT rule with nullable fields")
        void createsMinimalAssertRule() {
            RuleNode rule = new RuleNode(
                    "R002", "Check quantity", RuleNode.RuleType.ASSERT,
                    null, null, null, null, null,
                    0, true
            );
            assertEquals("R002", rule.code());
            assertEquals(RuleNode.RuleType.ASSERT, rule.type());
            assertNull(rule.scope());
            assertNull(rule.condition());
            assertNull(rule.target());
            assertNull(rule.expression());
            assertNull(rule.errorMessage());
            assertEquals(0, rule.priority());
            assertTrue(rule.enabled());
        }

        @Test
        @DisplayName("creates rule with disabled flag")
        void createsDisabledRule() {
            RuleNode rule = new RuleNode(
                    "R003", "Disabled rule", RuleNode.RuleType.ASSERT,
                    null, null, null, null, null,
                    0, false
            );
            assertFalse(rule.enabled());
        }

        @Test
        @DisplayName("creates rule with high priority")
        void createsHighPriorityRule() {
            RuleNode rule = new RuleNode(
                    "R004", "High priority", RuleNode.RuleType.SET,
                    null, null, null, null, null,
                    100, true
            );
            assertEquals(100, rule.priority());
        }
    }

    @Nested
    @DisplayName("equality")
    class Equality {

        @Test
        @DisplayName("equal rules are equal")
        void equalRules() {
            RuleNode a = new RuleNode("R001", "Rule", RuleNode.RuleType.SET,
                    null, null, null, null, null, 0, true);
            RuleNode b = new RuleNode("R001", "Rule", RuleNode.RuleType.SET,
                    null, null, null, null, null, 0, true);
            assertEquals(a, b);
            assertEquals(a.hashCode(), b.hashCode());
        }

        @Test
        @DisplayName("rules with different codes are not equal")
        void differentCodes() {
            RuleNode a = new RuleNode("R001", "Rule", RuleNode.RuleType.SET,
                    null, null, null, null, null, 0, true);
            RuleNode b = new RuleNode("R002", "Rule", RuleNode.RuleType.SET,
                    null, null, null, null, null, 0, true);
            assertNotEquals(a, b);
        }

        @Test
        @DisplayName("rules with different types are not equal")
        void differentTypes() {
            RuleNode a = new RuleNode("R001", "Rule", RuleNode.RuleType.SET,
                    null, null, null, null, null, 0, true);
            RuleNode b = new RuleNode("R001", "Rule", RuleNode.RuleType.ASSERT,
                    null, null, null, null, null, 0, true);
            assertNotEquals(a, b);
        }
    }
}
