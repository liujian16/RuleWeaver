package com.ruleweaver.core.compiler;

import com.ruleweaver.core.context.RuleContext;
import com.ruleweaver.core.context.ValidationError;
import com.ruleweaver.core.function.FunctionRegistry;
import com.ruleweaver.core.model.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class RuleCompilerTest {

    private FunctionRegistry registry;
    private RuleCompiler compiler;

    @BeforeEach
    void setUp() {
        registry = new FunctionRegistry();
        compiler = new RuleCompiler(registry);
    }

    // ---------------------------------------------------------------
    // SET rule compilation & execution
    // ---------------------------------------------------------------

    @Nested
    @DisplayName("SET rule compilation and execution")
    class SetRuleTests {

        @Test
        @DisplayName("compile and execute simple SET: WHEN status IS EMPTY THEN SET status = 'NEW'")
        void simpleSetRule() {
            // WHEN status IS EMPTY
            ExpressionNode condition = new UnaryOpNode("IS_EMPTY", new PathNode("status"));
            // SET status = "NEW"
            PathNode target = new PathNode("status");
            ExpressionNode expression = new LiteralNode("NEW", LiteralNode.LiteralType.STRING);

            RuleNode ruleNode = new RuleNode(
                    "R1", "Set default status", RuleNode.RuleType.SET,
                    null, condition, target, expression,
                    null, 10, true
            );

            List<CompiledRule> compiled = compiler.compile(List.of(ruleNode));
            assertEquals(1, compiled.size());

            CompiledRule compiledRule = compiled.get(0);
            assertEquals("R1", compiledRule.code());
            assertEquals(RuleNode.RuleType.SET, compiledRule.type());
            assertEquals(10, compiledRule.priority());
            assertNotNull(compiledRule.condition());
            assertNotNull(compiledRule.target());
            assertNotNull(compiledRule.expression());

            // Execute on data where status is absent
            Map<String, Object> data = new HashMap<>();
            RuleContext ctx = RuleContext.of(data);

            assertTrue(compiledRule.condition().test(ctx));

            // Apply expression and set value
            Object value = compiledRule.expression().apply(ctx);
            assertEquals("NEW", value);
            compiledRule.target().resolveAndSet(data, value);
            assertEquals("NEW", data.get("status"));
        }

        @Test
        @DisplayName("SET rule does not fire when condition is false")
        void setRuleConditionFalse() {
            ExpressionNode condition = new UnaryOpNode("IS_EMPTY", new PathNode("status"));
            PathNode target = new PathNode("status");
            ExpressionNode expression = new LiteralNode("NEW", LiteralNode.LiteralType.STRING);

            RuleNode ruleNode = new RuleNode(
                    "R1", "Set default status", RuleNode.RuleType.SET,
                    null, condition, target, expression,
                    null, 10, true
            );

            List<CompiledRule> compiled = compiler.compile(List.of(ruleNode));
            CompiledRule compiledRule = compiled.get(0);

            // Execute on data where status is already set
            Map<String, Object> data = new HashMap<>(Map.of("status", "EXISTING"));
            RuleContext ctx = RuleContext.of(data);

            assertFalse(compiledRule.condition().test(ctx));
        }

        @Test
        @DisplayName("SET rule with literal number expression")
        void setRuleWithNumber() {
            ExpressionNode condition = new UnaryOpNode("IS_EMPTY", new PathNode("quantity"));
            PathNode target = new PathNode("quantity");
            ExpressionNode expression = new LiteralNode(0, LiteralNode.LiteralType.NUMBER);

            RuleNode ruleNode = new RuleNode(
                    "R2", "Default quantity", RuleNode.RuleType.SET,
                    null, condition, target, expression,
                    null, 10, true
            );

            List<CompiledRule> compiled = compiler.compile(List.of(ruleNode));
            CompiledRule cr = compiled.get(0);

            Map<String, Object> data = new HashMap<>();
            RuleContext ctx = RuleContext.of(data);

            Object value = cr.expression().apply(ctx);
            assertEquals(0, value);
        }
    }

    // ---------------------------------------------------------------
    // ASSERT rule compilation & execution
    // ---------------------------------------------------------------

    @Nested
    @DisplayName("ASSERT rule compilation and execution")
    class AssertRuleTests {

        @Test
        @DisplayName("compile and execute ASSERT: name IS NOT EMPTY")
        void assertIsNotEmpty() {
            ExpressionNode condition = new UnaryOpNode("IS_NOT_EMPTY", new PathNode("name"));

            RuleNode ruleNode = new RuleNode(
                    "R4", "Name required", RuleNode.RuleType.ASSERT,
                    null, condition, null, null,
                    "Name must not be empty", 10, true
            );

            List<CompiledRule> compiled = compiler.compile(List.of(ruleNode));
            assertEquals(1, compiled.size());

            CompiledRule cr = compiled.get(0);
            assertEquals("R4", cr.code());
            assertEquals(RuleNode.RuleType.ASSERT, cr.type());
            assertNotNull(cr.condition());
            assertEquals("Name must not be empty", cr.errorMessage());

            // Pass: name exists
            Map<String, Object> data = new HashMap<>(Map.of("name", "Widget"));
            RuleContext ctx = RuleContext.of(data);
            assertTrue(cr.condition().test(ctx));

            // Fail: name is missing
            Map<String, Object> emptyData = new HashMap<>();
            RuleContext emptyCtx = RuleContext.of(emptyData);
            assertFalse(cr.condition().test(emptyCtx));
        }

        @Test
        @DisplayName("ASSERT with comparison: quantity > 0")
        void assertComparison() {
            ExpressionNode condition = new BinaryOpNode(
                    new PathNode("quantity"), ">", new LiteralNode(0, LiteralNode.LiteralType.NUMBER)
            );

            RuleNode ruleNode = new RuleNode(
                    "R5", "Positive quantity", RuleNode.RuleType.ASSERT,
                    null, condition, null, null,
                    "Quantity must be positive", 10, true
            );

            List<CompiledRule> compiled = compiler.compile(List.of(ruleNode));
            CompiledRule cr = compiled.get(0);

            // Pass
            Map<String, Object> goodData = new HashMap<>(Map.of("quantity", 5));
            RuleContext goodCtx = RuleContext.of(goodData);
            assertTrue(cr.condition().test(goodCtx));

            // Fail
            Map<String, Object> badData = new HashMap<>(Map.of("quantity", -1));
            RuleContext badCtx = RuleContext.of(badData);
            assertFalse(cr.condition().test(badCtx));
        }
    }

    // ---------------------------------------------------------------
    // Binary operators
    // ---------------------------------------------------------------

    @Nested
    @DisplayName("Binary operator compilation")
    class BinaryOpTests {

        @Test
        @DisplayName("AND logic: both conditions true")
        void andLogic() {
            ExpressionNode condition = new BinaryOpNode(
                    new UnaryOpNode("IS_NOT_EMPTY", new PathNode("name")),
                    "AND",
                    new UnaryOpNode("IS_NOT_EMPTY", new PathNode("code"))
            );

            RuleNode ruleNode = new RuleNode(
                    "R10", "Both required", RuleNode.RuleType.ASSERT,
                    null, condition, null, null, "Both required", 10, true
            );

            CompiledRule cr = compiler.compile(List.of(ruleNode)).get(0);

            // Both present -> true
            Map<String, Object> bothPresent = new HashMap<>(Map.of("name", "A", "code", "B"));
            assertTrue(cr.condition().test(RuleContext.of(bothPresent)));

            // Only one present -> false
            Map<String, Object> onlyName = new HashMap<>(Map.of("name", "A"));
            assertFalse(cr.condition().test(RuleContext.of(onlyName)));

            // Neither present -> false
            Map<String, Object> neither = new HashMap<>();
            assertFalse(cr.condition().test(RuleContext.of(neither)));
        }

        @Test
        @DisplayName("OR logic: at least one true")
        void orLogic() {
            ExpressionNode condition = new BinaryOpNode(
                    new UnaryOpNode("IS_NOT_EMPTY", new PathNode("email")),
                    "OR",
                    new UnaryOpNode("IS_NOT_EMPTY", new PathNode("phone"))
            );

            RuleNode ruleNode = new RuleNode(
                    "R11", "Contact required", RuleNode.RuleType.ASSERT,
                    null, condition, null, null, "Contact info required", 10, true
            );

            CompiledRule cr = compiler.compile(List.of(ruleNode)).get(0);

            // Email present -> true
            assertTrue(cr.condition().test(RuleContext.of(new HashMap<>(Map.of("email", "a@b.com")))));
            // Phone present -> true
            assertTrue(cr.condition().test(RuleContext.of(new HashMap<>(Map.of("phone", "123")))));
            // Neither -> false
            assertFalse(cr.condition().test(RuleContext.of(new HashMap<>())));
        }

        @Test
        @DisplayName("NOT operator: negate condition")
        void notOperator() {
            ExpressionNode condition = new UnaryOpNode("NOT",
                    new UnaryOpNode("IS_EMPTY", new PathNode("status"))
            );

            RuleNode ruleNode = new RuleNode(
                    "R12", "Status exists", RuleNode.RuleType.ASSERT,
                    null, condition, null, null, "Status must exist", 10, true
            );

            CompiledRule cr = compiler.compile(List.of(ruleNode)).get(0);

            // status present -> NOT(IS_EMPTY) = true
            assertTrue(cr.condition().test(RuleContext.of(new HashMap<>(Map.of("status", "A")))));
            // status absent -> NOT(IS_EMPTY) = NOT(true) = false
            assertFalse(cr.condition().test(RuleContext.of(new HashMap<>())));
        }

        @Test
        @DisplayName("comparison operators: =, !=, >, <, >=, <=")
        void comparisonOperators() {
            // Test = operator
            ExpressionNode eqCondition = new BinaryOpNode(
                    new PathNode("status"), "=", new LiteralNode("ACTIVE", LiteralNode.LiteralType.STRING)
            );
            CompiledRule eqRule = compileCondition(eqCondition);
            assertTrue(eqRule.condition().test(RuleContext.of(new HashMap<>(Map.of("status", "ACTIVE")))));
            assertFalse(eqRule.condition().test(RuleContext.of(new HashMap<>(Map.of("status", "INACTIVE")))));

            // Test != operator
            ExpressionNode neqCondition = new BinaryOpNode(
                    new PathNode("status"), "!=", new LiteralNode("ACTIVE", LiteralNode.LiteralType.STRING)
            );
            CompiledRule neqRule = compileCondition(neqCondition);
            assertFalse(neqRule.condition().test(RuleContext.of(new HashMap<>(Map.of("status", "ACTIVE")))));
            assertTrue(neqRule.condition().test(RuleContext.of(new HashMap<>(Map.of("status", "INACTIVE")))));

            // Test >= operator (numbers)
            ExpressionNode geCondition = new BinaryOpNode(
                    new PathNode("qty"), ">=", new LiteralNode(5, LiteralNode.LiteralType.NUMBER)
            );
            CompiledRule geRule = compileCondition(geCondition);
            assertTrue(geRule.condition().test(RuleContext.of(new HashMap<>(Map.of("qty", 5)))));
            assertTrue(geRule.condition().test(RuleContext.of(new HashMap<>(Map.of("qty", 10)))));
            assertFalse(geRule.condition().test(RuleContext.of(new HashMap<>(Map.of("qty", 3)))));

            // Test <= operator (numbers)
            ExpressionNode leCondition = new BinaryOpNode(
                    new PathNode("qty"), "<=", new LiteralNode(5, LiteralNode.LiteralType.NUMBER)
            );
            CompiledRule leRule = compileCondition(leCondition);
            assertTrue(leRule.condition().test(RuleContext.of(new HashMap<>(Map.of("qty", 5)))));
            assertTrue(leRule.condition().test(RuleContext.of(new HashMap<>(Map.of("qty", 3)))));
            assertFalse(leRule.condition().test(RuleContext.of(new HashMap<>(Map.of("qty", 10)))));
        }

        private CompiledRule compileCondition(ExpressionNode condition) {
            RuleNode ruleNode = new RuleNode(
                    "TEST", "test", RuleNode.RuleType.ASSERT,
                    null, condition, null, null, "error", 10, true
            );
            return compiler.compile(List.of(ruleNode)).get(0);
        }
    }

    // ---------------------------------------------------------------
    // Number type coercion
    // ---------------------------------------------------------------

    @Nested
    @DisplayName("Number type coercion")
    class CoercionTests {

        @Test
        @DisplayName("Integer vs Double comparison: 5 >= 5.0")
        void integerDoubleComparison() {
            ExpressionNode condition = new BinaryOpNode(
                    new PathNode("value"), ">=", new LiteralNode(5.0, LiteralNode.LiteralType.NUMBER)
            );
            CompiledRule cr = compileCondition(condition);

            // value is Integer 5, comparing to Double 5.0
            assertTrue(cr.condition().test(RuleContext.of(new HashMap<>(Map.of("value", 5)))));
        }

        @Test
        @DisplayName("Double vs Integer comparison: 3.5 > 3")
        void doubleIntegerComparison() {
            ExpressionNode condition = new BinaryOpNode(
                    new PathNode("value"), ">", new LiteralNode(3, LiteralNode.LiteralType.NUMBER)
            );
            CompiledRule cr = compileCondition(condition);

            assertTrue(cr.condition().test(RuleContext.of(new HashMap<>(Map.of("value", 3.5)))));
        }

        private CompiledRule compileCondition(ExpressionNode condition) {
            RuleNode ruleNode = new RuleNode(
                    "TEST", "test", RuleNode.RuleType.ASSERT,
                    null, condition, null, null, "error", 10, true
            );
            return compiler.compile(List.of(ruleNode)).get(0);
        }
    }

    // ---------------------------------------------------------------
    // Function call compilation
    // ---------------------------------------------------------------

    @Nested
    @DisplayName("Function call compilation")
    class FunctionTests {

        @Test
        @DisplayName("PARAM function: retrieves external parameter")
        void paramFunction() {
            ExpressionNode expression = new FunctionCallNode("PARAM",
                    List.of(new LiteralNode("taxRate", LiteralNode.LiteralType.STRING))
            );

            RuleNode ruleNode = new RuleNode(
                    "R20", "Set tax rate", RuleNode.RuleType.SET,
                    null, null, new PathNode("taxRate"), expression,
                    null, 10, true
            );

            CompiledRule cr = compiler.compile(List.of(ruleNode)).get(0);
            assertNotNull(cr.expression());

            RuleContext ctx = RuleContext.of(new HashMap<>()).withParam("taxRate", 0.15);
            Object result = cr.expression().apply(ctx);
            assertEquals(0.15, result);
        }

        @Test
        @DisplayName("custom function registered in registry")
        void customFunction() {
            registry.register("DOUBLE", (args, ctx) -> {
                Number n = (Number) args.get(0);
                return n.doubleValue() * 2;
            });

            ExpressionNode expression = new FunctionCallNode("DOUBLE",
                    List.of(new PathNode("quantity"))
            );

            RuleNode ruleNode = new RuleNode(
                    "R21", "Double quantity", RuleNode.RuleType.SET,
                    null, null, new PathNode("doubledQty"), expression,
                    null, 10, true
            );

            CompiledRule cr = compiler.compile(List.of(ruleNode)).get(0);
            RuleContext ctx = RuleContext.of(new HashMap<>(Map.of("quantity", 7)));

            Object result = cr.expression().apply(ctx);
            assertEquals(14.0, result);
        }
    }

    // ---------------------------------------------------------------
    // CASE expression compilation
    // ---------------------------------------------------------------

    @Nested
    @DisplayName("CASE expression compilation")
    class CaseTests {

        @Test
        @DisplayName("CASE WHEN ... THEN ... ELSE ... END")
        void caseExpression() {
            ExpressionNode expression = new CaseNode(
                    List.of(
                            new CaseNode.CaseWhenClause(
                                    new BinaryOpNode(new PathNode("type"), "=", new LiteralNode("A", LiteralNode.LiteralType.STRING)),
                                    new LiteralNode("TypeA", LiteralNode.LiteralType.STRING)
                            ),
                            new CaseNode.CaseWhenClause(
                                    new BinaryOpNode(new PathNode("type"), "=", new LiteralNode("B", LiteralNode.LiteralType.STRING)),
                                    new LiteralNode("TypeB", LiteralNode.LiteralType.STRING)
                            )
                    ),
                    Optional.of(new LiteralNode("Unknown", LiteralNode.LiteralType.STRING))
            );

            RuleNode ruleNode = new RuleNode(
                    "R30", "Classify type", RuleNode.RuleType.SET,
                    null, null, new PathNode("classification"), expression,
                    null, 10, true
            );

            CompiledRule cr = compiler.compile(List.of(ruleNode)).get(0);
            assertNotNull(cr.expression());

            // type = "A" -> "TypeA"
            RuleContext ctxA = RuleContext.of(new HashMap<>(Map.of("type", "A")));
            assertEquals("TypeA", cr.expression().apply(ctxA));

            // type = "B" -> "TypeB"
            RuleContext ctxB = RuleContext.of(new HashMap<>(Map.of("type", "B")));
            assertEquals("TypeB", cr.expression().apply(ctxB));

            // type = "C" -> "Unknown" (else)
            RuleContext ctxC = RuleContext.of(new HashMap<>(Map.of("type", "C")));
            assertEquals("Unknown", cr.expression().apply(ctxC));
        }

        @Test
        @DisplayName("CASE without ELSE returns null when no match")
        void caseWithoutElse() {
            ExpressionNode expression = new CaseNode(
                    List.of(
                            new CaseNode.CaseWhenClause(
                                    new BinaryOpNode(new PathNode("status"), "=", new LiteralNode("ACTIVE", LiteralNode.LiteralType.STRING)),
                                    new LiteralNode("Yes", LiteralNode.LiteralType.STRING)
                            )
                    ),
                    Optional.empty()
            );

            RuleNode ruleNode = new RuleNode(
                    "R31", "Active check", RuleNode.RuleType.SET,
                    null, null, new PathNode("isActive"), expression,
                    null, 10, true
            );

            CompiledRule cr = compiler.compile(List.of(ruleNode)).get(0);

            // No match and no ELSE -> null
            RuleContext ctx = RuleContext.of(new HashMap<>(Map.of("status", "INACTIVE")));
            assertNull(cr.expression().apply(ctx));
        }
    }

    // ---------------------------------------------------------------
    // Scope compilation
    // ---------------------------------------------------------------

    @Nested
    @DisplayName("Scope compilation")
    class ScopeTests {

        @Test
        @DisplayName("scope is compiled with path and forEach flag")
        void scopeCompilation() {
            ScopeNode scopeNode = new ScopeNode("material.units", true);
            ExpressionNode condition = new UnaryOpNode("IS_NOT_EMPTY", new PathNode("code"));
            ExpressionNode expression = new LiteralNode("VALID", LiteralNode.LiteralType.STRING);

            RuleNode ruleNode = new RuleNode(
                    "R40", "Validate unit codes", RuleNode.RuleType.SET,
                    scopeNode, condition, new PathNode("codeStatus"), expression,
                    null, 10, true
            );

            CompiledRule cr = compiler.compile(List.of(ruleNode)).get(0);
            assertNotNull(cr.scope());
            assertEquals("material.units", cr.scope().path().originalPath());
            assertTrue(cr.scope().forEach());
        }
    }

    // ---------------------------------------------------------------
    // Multiple rules compilation
    // ---------------------------------------------------------------

    @Nested
    @DisplayName("Multiple rules compilation")
    class MultipleRulesTests {

        @Test
        @DisplayName("compile multiple rules preserves order and data")
        void multipleRules() {
            RuleNode r1 = new RuleNode("R1", "Rule 1", RuleNode.RuleType.SET,
                    null,
                    new UnaryOpNode("IS_EMPTY", new PathNode("status")),
                    new PathNode("status"),
                    new LiteralNode("NEW", LiteralNode.LiteralType.STRING),
                    null, 10, true
            );

            RuleNode r2 = new RuleNode("R2", "Rule 2", RuleNode.RuleType.ASSERT,
                    null,
                    new UnaryOpNode("IS_NOT_EMPTY", new PathNode("name")),
                    null, null,
                    "Name required", 20, true
            );

            List<CompiledRule> compiled = compiler.compile(List.of(r1, r2));
            assertEquals(2, compiled.size());

            assertEquals("R1", compiled.get(0).code());
            assertEquals(RuleNode.RuleType.SET, compiled.get(0).type());

            assertEquals("R2", compiled.get(1).code());
            assertEquals(RuleNode.RuleType.ASSERT, compiled.get(1).type());
        }
    }

    // ---------------------------------------------------------------
    // Rule with null condition (unconditional)
    // ---------------------------------------------------------------

    @Nested
    @DisplayName("Unconditional rules")
    class UnconditionalTests {

        @Test
        @DisplayName("rule with null condition always fires")
        void nullCondition() {
            RuleNode ruleNode = new RuleNode(
                    "R50", "Always set", RuleNode.RuleType.SET,
                    null, null, new PathNode("flag"), new LiteralNode(true, LiteralNode.LiteralType.BOOLEAN),
                    null, 10, true
            );

            CompiledRule cr = compiler.compile(List.of(ruleNode)).get(0);

            // condition should be null for unconditional rules
            assertNull(cr.condition());
        }
    }

    // ---------------------------------------------------------------
    // Priority and enabled flag
    // ---------------------------------------------------------------

    @Nested
    @DisplayName("Metadata preservation")
    class MetadataTests {

        @Test
        @DisplayName("priority and enabled preserved in compiled rule")
        void metadataPreserved() {
            RuleNode ruleNode = new RuleNode(
                    "R60", "Priority test", RuleNode.RuleType.SET,
                    null, null, new PathNode("x"), new LiteralNode(1, LiteralNode.LiteralType.NUMBER),
                    null, 99, false
            );

            CompiledRule cr = compiler.compile(List.of(ruleNode)).get(0);
            assertEquals(99, cr.priority());
            assertFalse(cr.enabled());
        }
    }

    // ---------------------------------------------------------------
    // Comparison with path on both sides
    // ---------------------------------------------------------------

    @Nested
    @DisplayName("Path vs Path comparison")
    class PathComparisonTests {

        @Test
        @DisplayName("startDate <= endDate")
        void pathVsPathComparison() {
            ExpressionNode condition = new BinaryOpNode(
                    new PathNode("startDate"), "<=", new PathNode("endDate")
            );

            RuleNode ruleNode = new RuleNode(
                    "R70", "Date order", RuleNode.RuleType.ASSERT,
                    null, condition, null, null,
                    "startDate must be <= endDate", 10, true
            );

            CompiledRule cr = compiler.compile(List.of(ruleNode)).get(0);

            // String comparison: "2024-01-01" <= "2024-12-31"
            Map<String, Object> goodData = new HashMap<>();
            goodData.put("startDate", "2024-01-01");
            goodData.put("endDate", "2024-12-31");
            assertTrue(cr.condition().test(RuleContext.of(goodData)));

            // String comparison: "2025-01-01" <= "2024-12-31" -> false
            Map<String, Object> badData = new HashMap<>();
            badData.put("startDate", "2025-01-01");
            badData.put("endDate", "2024-12-31");
            assertFalse(cr.condition().test(RuleContext.of(badData)));
        }
    }
}
