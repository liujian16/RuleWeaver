package com.ruleweaver.core.engine;

import com.ruleweaver.core.context.RuleContext;
import com.ruleweaver.core.context.RuleResult;
import com.ruleweaver.core.context.ValidationError;
import com.ruleweaver.core.model.*;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

/**
 * TDD tests for {@link RuleEngine}.
 *
 * Uses realistic material data to verify rule execution:
 * SET rules enrich data, ASSERT rules validate data.
 */
class RuleEngineTest {

    // ---------------------------------------------------------------
    // Test data helpers
    // ---------------------------------------------------------------

    /**
     * Create a fresh material data map with null defaults for fields
     * that rules will set.
     */
    private Map<String, Object> createMaterialData() {
        Map<String, Object> material = new HashMap<>();
        material.put("status", null);
        material.put("org", null);
        material.put("taxRate", null);
        material.put("type", "RAW");
        material.put("name", "Bolt");
        material.put("startDate", "2024-01-01");
        material.put("endDate", "2024-12-31");
        material.put("batchEnabled", true);
        material.put("stockEnabled", false);

        Map<String, Object> data = new HashMap<>();
        data.put("material", material);
        return data;
    }

    private RuleContext createContext(Map<String, Object> data) {
        return RuleContext.of(data);
    }

    // ---------------------------------------------------------------
    // Test 1: SET default value
    // ---------------------------------------------------------------

    @Nested
    @DisplayName("Test 1: SET default value - status IS EMPTY -> SET status = NEW")
    class SetDefaultValue {

        @Test
        @DisplayName("Should set status to NEW when it is null")
        void shouldSetStatusToNewWhenEmpty() {
            // Given: status is null
            Map<String, Object> data = createMaterialData();
            assertNull(data.get("material.status") == null ? null : ((Map<?,?>) data.get("material")).get("status"));

            // Rule: IF material.status IS EMPTY THEN SET material.status = "NEW"
            RuleNode rule = new RuleNode(
                    "R1", "Set default status",
                    RuleNode.RuleType.SET,
                    null,
                    new UnaryOpNode("IS_EMPTY", new PathNode("material.status")),
                    new PathNode("material.status"),
                    new LiteralNode("NEW", LiteralNode.LiteralType.STRING),
                    null,
                    1,
                    true
            );

            // When
            RuleEngine engine = RuleEngine.compile(List.of(rule));
            RuleResult result = engine.execute(createContext(data));

            // Then
            @SuppressWarnings("unchecked")
            Map<String, Object> material = (Map<String, Object>) result.data().get("material");
            assertEquals("NEW", material.get("status"));
            assertFalse(result.hasErrors());
        }
    }

    // ---------------------------------------------------------------
    // Test 2: SET with PARAM function
    // ---------------------------------------------------------------

    @Nested
    @DisplayName("Test 2: SET with PARAM - org IS EMPTY -> SET org = PARAM(orgId)")
    class SetWithParam {

        @Test
        @DisplayName("Should set org from PARAM when org is null")
        void shouldSetOrgFromParam() {
            Map<String, Object> data = createMaterialData();

            // Rule: IF material.org IS EMPTY THEN SET material.org = PARAM("orgId")
            RuleNode rule = new RuleNode(
                    "R2", "Set org from param",
                    RuleNode.RuleType.SET,
                    null,
                    new UnaryOpNode("IS_EMPTY", new PathNode("material.org")),
                    new PathNode("material.org"),
                    new FunctionCallNode("PARAM", List.of(new LiteralNode("orgId", LiteralNode.LiteralType.STRING))),
                    null,
                    2,
                    true
            );

            RuleEngine engine = RuleEngine.compile(List.of(rule));
            RuleContext ctx = createContext(data).withParam("orgId", "ORG001");
            RuleResult result = engine.execute(ctx);

            @SuppressWarnings("unchecked")
            Map<String, Object> material = (Map<String, Object>) result.data().get("material");
            assertEquals("ORG001", material.get("org"));
        }
    }

    // ---------------------------------------------------------------
    // Test 3: SET with CASE expression
    // ---------------------------------------------------------------

    @Nested
    @DisplayName("Test 3: SET with CASE - taxRate based on type")
    class SetWithCase {

        @Test
        @DisplayName("Should set taxRate=13 when type=RAW via CASE")
        void shouldSetTaxRateViaCase() {
            Map<String, Object> data = createMaterialData();

            // CASE expression:
            // WHEN material.type = "RAW" THEN 13
            // WHEN material.type = "FINISHED" THEN 9
            // ELSE 6
            CaseNode caseExpr = new CaseNode(
                    List.of(
                            new CaseNode.CaseWhenClause(
                                    new BinaryOpNode(new PathNode("material.type"), "=", new LiteralNode("RAW", LiteralNode.LiteralType.STRING)),
                                    new LiteralNode(13, LiteralNode.LiteralType.NUMBER)
                            ),
                            new CaseNode.CaseWhenClause(
                                    new BinaryOpNode(new PathNode("material.type"), "=", new LiteralNode("FINISHED", LiteralNode.LiteralType.STRING)),
                                    new LiteralNode(9, LiteralNode.LiteralType.NUMBER)
                            )
                    ),
                    Optional.of(new LiteralNode(6, LiteralNode.LiteralType.NUMBER))
            );

            // Rule: IF material.taxRate IS EMPTY THEN SET material.taxRate = CASE(...)
            RuleNode rule = new RuleNode(
                    "R3", "Set tax rate by type",
                    RuleNode.RuleType.SET,
                    null,
                    new UnaryOpNode("IS_EMPTY", new PathNode("material.taxRate")),
                    new PathNode("material.taxRate"),
                    caseExpr,
                    null,
                    3,
                    true
            );

            RuleEngine engine = RuleEngine.compile(List.of(rule));
            RuleResult result = engine.execute(createContext(data));

            @SuppressWarnings("unchecked")
            Map<String, Object> material = (Map<String, Object>) result.data().get("material");
            assertEquals(13, material.get("taxRate"));
        }

        @Test
        @DisplayName("CASE should match FINISHED type with taxRate=9")
        void shouldMatchFinishedType() {
            Map<String, Object> data = createMaterialData();
            ((Map<String, Object>) data.get("material")).put("type", "FINISHED");

            CaseNode caseExpr = new CaseNode(
                    List.of(
                            new CaseNode.CaseWhenClause(
                                    new BinaryOpNode(new PathNode("material.type"), "=", new LiteralNode("RAW", LiteralNode.LiteralType.STRING)),
                                    new LiteralNode(13, LiteralNode.LiteralType.NUMBER)
                            ),
                            new CaseNode.CaseWhenClause(
                                    new BinaryOpNode(new PathNode("material.type"), "=", new LiteralNode("FINISHED", LiteralNode.LiteralType.STRING)),
                                    new LiteralNode(9, LiteralNode.LiteralType.NUMBER)
                            )
                    ),
                    Optional.of(new LiteralNode(6, LiteralNode.LiteralType.NUMBER))
            );

            RuleNode rule = new RuleNode(
                    "R3", "Set tax rate by type",
                    RuleNode.RuleType.SET,
                    null,
                    new UnaryOpNode("IS_EMPTY", new PathNode("material.taxRate")),
                    new PathNode("material.taxRate"),
                    caseExpr,
                    null,
                    3,
                    true
            );

            RuleEngine engine = RuleEngine.compile(List.of(rule));
            RuleResult result = engine.execute(createContext(data));

            @SuppressWarnings("unchecked")
            Map<String, Object> material = (Map<String, Object>) result.data().get("material");
            assertEquals(9, material.get("taxRate"));
        }

        @Test
        @DisplayName("CASE should return else value when no match")
        void shouldReturnElseValue() {
            Map<String, Object> data = createMaterialData();
            ((Map<String, Object>) data.get("material")).put("type", "SEMI");

            CaseNode caseExpr = new CaseNode(
                    List.of(
                            new CaseNode.CaseWhenClause(
                                    new BinaryOpNode(new PathNode("material.type"), "=", new LiteralNode("RAW", LiteralNode.LiteralType.STRING)),
                                    new LiteralNode(13, LiteralNode.LiteralType.NUMBER)
                            )
                    ),
                    Optional.of(new LiteralNode(6, LiteralNode.LiteralType.NUMBER))
            );

            RuleNode rule = new RuleNode(
                    "R3", "Set tax rate by type",
                    RuleNode.RuleType.SET,
                    null,
                    new UnaryOpNode("IS_EMPTY", new PathNode("material.taxRate")),
                    new PathNode("material.taxRate"),
                    caseExpr,
                    null,
                    3,
                    true
            );

            RuleEngine engine = RuleEngine.compile(List.of(rule));
            RuleResult result = engine.execute(createContext(data));

            @SuppressWarnings("unchecked")
            Map<String, Object> material = (Map<String, Object>) result.data().get("material");
            assertEquals(6, material.get("taxRate"));
        }
    }

    // ---------------------------------------------------------------
    // Test 4: SET condition false - don't overwrite existing value
    // ---------------------------------------------------------------

    @Nested
    @DisplayName("Test 4: SET condition false - existing value not overwritten")
    class SetConditionFalse {

        @Test
        @DisplayName("Should not overwrite status when already set")
        void shouldNotOverwriteExistingStatus() {
            Map<String, Object> data = createMaterialData();
            ((Map<String, Object>) data.get("material")).put("status", "ACTIVE");

            // Rule: IF material.status IS EMPTY THEN SET material.status = "NEW"
            RuleNode rule = new RuleNode(
                    "R1", "Set default status",
                    RuleNode.RuleType.SET,
                    null,
                    new UnaryOpNode("IS_EMPTY", new PathNode("material.status")),
                    new PathNode("material.status"),
                    new LiteralNode("NEW", LiteralNode.LiteralType.STRING),
                    null,
                    1,
                    true
            );

            RuleEngine engine = RuleEngine.compile(List.of(rule));
            RuleResult result = engine.execute(createContext(data));

            @SuppressWarnings("unchecked")
            Map<String, Object> material = (Map<String, Object>) result.data().get("material");
            assertEquals("ACTIVE", material.get("status"));
        }
    }

    // ---------------------------------------------------------------
    // Test 5: ASSERT passes - name IS NOT EMPTY
    // ---------------------------------------------------------------

    @Nested
    @DisplayName("Test 5: ASSERT passes - name IS NOT EMPTY -> no error")
    class AssertPasses {

        @Test
        @DisplayName("Should not produce error when name is not empty")
        void shouldPassWhenNameNotEmpty() {
            Map<String, Object> data = createMaterialData();
            // name = "Bolt" is set

            // Rule: ASSERT material.name IS NOT EMPTY -> passes
            RuleNode rule = new RuleNode(
                    "R4", "Name required",
                    RuleNode.RuleType.ASSERT,
                    null,
                    new UnaryOpNode("IS_NOT_EMPTY", new PathNode("material.name")),
                    new PathNode("material.name"),
                    null,
                    "Material name is required",
                    4,
                    true
            );

            RuleEngine engine = RuleEngine.compile(List.of(rule));
            RuleResult result = engine.execute(createContext(data));

            assertFalse(result.hasErrors());
        }
    }

    // ---------------------------------------------------------------
    // Test 6: ASSERT fails - name is empty
    // ---------------------------------------------------------------

    @Nested
    @DisplayName("Test 6: ASSERT fails - name is empty -> error collected")
    class AssertFails {

        @Test
        @DisplayName("Should produce error when name is empty")
        void shouldFailWhenNameEmpty() {
            Map<String, Object> data = createMaterialData();
            ((Map<String, Object>) data.get("material")).put("name", null);

            RuleNode rule = new RuleNode(
                    "R4", "Name required",
                    RuleNode.RuleType.ASSERT,
                    null,
                    new UnaryOpNode("IS_NOT_EMPTY", new PathNode("material.name")),
                    new PathNode("material.name"),
                    null,
                    "Material name is required",
                    4,
                    true
            );

            RuleEngine engine = RuleEngine.compile(List.of(rule));
            RuleResult result = engine.execute(createContext(data));

            assertTrue(result.hasErrors());
            assertEquals(1, result.errors().size());
            ValidationError error = result.errors().get(0);
            assertEquals("R4", error.ruleCode());
            assertEquals("material.name", error.field());
            assertEquals("Material name is required", error.message());
            assertEquals(ValidationError.Severity.ERROR, error.severity());
        }
    }

    // ---------------------------------------------------------------
    // Test 7: ASSERT comparison passes - startDate <= endDate
    // ---------------------------------------------------------------

    @Nested
    @DisplayName("Test 7: ASSERT comparison passes - startDate <= endDate")
    class AssertComparisonPasses {

        @Test
        @DisplayName("Should not produce error when startDate <= endDate")
        void shouldPassWhenStartDateBeforeEndDate() {
            Map<String, Object> data = createMaterialData();
            // startDate = "2024-01-01", endDate = "2024-12-31"

            // ASSERT material.startDate <= material.endDate
            RuleNode rule = new RuleNode(
                    "R5", "Date range valid",
                    RuleNode.RuleType.ASSERT,
                    null,
                    new BinaryOpNode(new PathNode("material.startDate"), "<=", new PathNode("material.endDate")),
                    new PathNode("material.startDate"),
                    null,
                    "Start date must be before or equal to end date",
                    5,
                    true
            );

            RuleEngine engine = RuleEngine.compile(List.of(rule));
            RuleResult result = engine.execute(createContext(data));

            assertFalse(result.hasErrors());
        }
    }

    // ---------------------------------------------------------------
    // Test 8: ASSERT comparison fails - startDate > endDate
    // ---------------------------------------------------------------

    @Nested
    @DisplayName("Test 8: ASSERT comparison fails - startDate > endDate")
    class AssertComparisonFails {

        @Test
        @DisplayName("Should produce error when startDate > endDate")
        void shouldFailWhenStartDateAfterEndDate() {
            Map<String, Object> data = createMaterialData();
            ((Map<String, Object>) data.get("material")).put("startDate", "2025-01-01");
            ((Map<String, Object>) data.get("material")).put("endDate", "2024-12-31");

            RuleNode rule = new RuleNode(
                    "R5", "Date range valid",
                    RuleNode.RuleType.ASSERT,
                    null,
                    new BinaryOpNode(new PathNode("material.startDate"), "<=", new PathNode("material.endDate")),
                    new PathNode("material.startDate"),
                    null,
                    "Start date must be before or equal to end date",
                    5,
                    true
            );

            RuleEngine engine = RuleEngine.compile(List.of(rule));
            RuleResult result = engine.execute(createContext(data));

            assertTrue(result.hasErrors());
            assertEquals(1, result.errors().size());
            assertEquals("R5", result.errors().get(0).ruleCode());
            assertEquals("Start date must be before or equal to end date", result.errors().get(0).message());
        }
    }

    // ---------------------------------------------------------------
    // Test 9: Multiple rules pipeline - SET then ASSERT
    // ---------------------------------------------------------------

    @Nested
    @DisplayName("Test 9: Multiple rules pipeline - SET enriches, ASSERT validates")
    class MultipleRulesPipeline {

        @Test
        @DisplayName("SET rule enriches data, ASSERT rule sees enriched value")
        void setThenAssertPipeline() {
            Map<String, Object> data = createMaterialData();
            // status = null, name = "Bolt"

            // R1 (SET, priority 1): IF material.status IS EMPTY THEN SET material.status = "NEW"
            RuleNode r1 = new RuleNode(
                    "R1", "Set default status",
                    RuleNode.RuleType.SET,
                    null,
                    new UnaryOpNode("IS_EMPTY", new PathNode("material.status")),
                    new PathNode("material.status"),
                    new LiteralNode("NEW", LiteralNode.LiteralType.STRING),
                    null,
                    1,
                    true
            );

            // R4 (ASSERT, priority 4): ASSERT material.status IS NOT EMPTY
            RuleNode r4 = new RuleNode(
                    "R4", "Status required",
                    RuleNode.RuleType.ASSERT,
                    null,
                    new UnaryOpNode("IS_NOT_EMPTY", new PathNode("material.status")),
                    new PathNode("material.status"),
                    null,
                    "Material status is required",
                    4,
                    true
            );

            // SET runs first (Phase 1), then ASSERT runs (Phase 2)
            // So by the time ASSERT checks, status = "NEW"
            RuleEngine engine = RuleEngine.compile(List.of(r1, r4));
            RuleResult result = engine.execute(createContext(data));

            @SuppressWarnings("unchecked")
            Map<String, Object> material = (Map<String, Object>) result.data().get("material");
            assertEquals("NEW", material.get("status"));
            assertFalse(result.hasErrors(), "ASSERT should pass because SET enriched status first");
        }

        @Test
        @DisplayName("SET with PARAM, then ASSERT validates enriched data")
        void setWithParamThenAssert() {
            Map<String, Object> data = createMaterialData();

            // SET: IF material.org IS EMPTY THEN SET org = PARAM("orgId")
            RuleNode setOrg = new RuleNode(
                    "R2", "Set org from param",
                    RuleNode.RuleType.SET,
                    null,
                    new UnaryOpNode("IS_EMPTY", new PathNode("material.org")),
                    new PathNode("material.org"),
                    new FunctionCallNode("PARAM", List.of(new LiteralNode("orgId", LiteralNode.LiteralType.STRING))),
                    null,
                    2,
                    true
            );

            // ASSERT: material.org IS NOT EMPTY
            RuleNode assertOrg = new RuleNode(
                    "R6", "Org required",
                    RuleNode.RuleType.ASSERT,
                    null,
                    new UnaryOpNode("IS_NOT_EMPTY", new PathNode("material.org")),
                    new PathNode("material.org"),
                    null,
                    "Organization is required",
                    6,
                    true
            );

            RuleEngine engine = RuleEngine.compile(List.of(setOrg, assertOrg));
            RuleContext ctx = createContext(data).withParam("orgId", "ORG001");
            RuleResult result = engine.execute(ctx);

            @SuppressWarnings("unchecked")
            Map<String, Object> material = (Map<String, Object>) result.data().get("material");
            assertEquals("ORG001", material.get("org"));
            assertFalse(result.hasErrors());
        }
    }

    // ---------------------------------------------------------------
    // Test 10: Disabled rules skipped
    // ---------------------------------------------------------------

    @Nested
    @DisplayName("Test 10: Disabled rules are skipped")
    class DisabledRulesSkipped {

        @Test
        @DisplayName("Disabled SET rule should not execute")
        void disabledSetRuleShouldNotExecute() {
            Map<String, Object> data = createMaterialData();

            RuleNode rule = new RuleNode(
                    "R1", "Set default status",
                    RuleNode.RuleType.SET,
                    null,
                    new UnaryOpNode("IS_EMPTY", new PathNode("material.status")),
                    new PathNode("material.status"),
                    new LiteralNode("NEW", LiteralNode.LiteralType.STRING),
                    null,
                    1,
                    false  // DISABLED
            );

            RuleEngine engine = RuleEngine.compile(List.of(rule));
            RuleResult result = engine.execute(createContext(data));

            @SuppressWarnings("unchecked")
            Map<String, Object> material = (Map<String, Object>) result.data().get("material");
            assertNull(material.get("status"), "Disabled rule should not modify data");
        }

        @Test
        @DisplayName("Disabled ASSERT rule should not produce error")
        void disabledAssertRuleShouldNotProduceError() {
            Map<String, Object> data = createMaterialData();
            ((Map<String, Object>) data.get("material")).put("name", null);

            RuleNode rule = new RuleNode(
                    "R4", "Name required",
                    RuleNode.RuleType.ASSERT,
                    null,
                    new UnaryOpNode("IS_NOT_EMPTY", new PathNode("material.name")),
                    new PathNode("material.name"),
                    null,
                    "Material name is required",
                    4,
                    false  // DISABLED
            );

            RuleEngine engine = RuleEngine.compile(List.of(rule));
            RuleResult result = engine.execute(createContext(data));

            assertFalse(result.hasErrors(), "Disabled ASSERT rule should not produce errors");
        }
    }

    // ---------------------------------------------------------------
    // Test 11: Priority ordering
    // ---------------------------------------------------------------

    @Nested
    @DisplayName("Test 11: Priority ordering - lower number executes first")
    class PriorityOrdering {

        @Test
        @DisplayName("Lower priority SET rule executes first")
        void lowerPriorityExecutesFirst() {
            Map<String, Object> data = createMaterialData();

            // R10 (priority 10): SET status = "LATE" - this runs SECOND
            RuleNode r10 = new RuleNode(
                    "R10", "Set status late",
                    RuleNode.RuleType.SET,
                    null,
                    null,  // no condition - always applies
                    new PathNode("material.status"),
                    new LiteralNode("LATE", LiteralNode.LiteralType.STRING),
                    null,
                    10,
                    true
            );

            // R1 (priority 1): SET status = "EARLY" - this runs FIRST
            RuleNode r1 = new RuleNode(
                    "R1", "Set status early",
                    RuleNode.RuleType.SET,
                    null,
                    null,  // no condition - always applies
                    new PathNode("material.status"),
                    new LiteralNode("EARLY", LiteralNode.LiteralType.STRING),
                    null,
                    1,
                    true
            );

            // R1 (priority 1) runs first, sets status = "EARLY"
            // R10 (priority 10) runs second, overwrites status = "LATE"
            // Final value should be "LATE" (last writer wins)
            RuleEngine engine = RuleEngine.compile(List.of(r10, r1));  // Pass in reverse order
            RuleResult result = engine.execute(createContext(data));

            @SuppressWarnings("unchecked")
            Map<String, Object> material = (Map<String, Object>) result.data().get("material");
            assertEquals("LATE", material.get("status"),
                    "Priority 10 runs after priority 1, so final value is LATE");
        }

        @Test
        @DisplayName("ASSERT rules execute in priority order after all SET rules")
        void assertPriorityOrder() {
            Map<String, Object> data = createMaterialData();
            ((Map<String, Object>) data.get("material")).put("name", null);
            ((Map<String, Object>) data.get("material")).put("status", null);

            // ASSERT R10 (priority 10): name IS NOT EMPTY
            RuleNode r10 = new RuleNode(
                    "R10", "Name required",
                    RuleNode.RuleType.ASSERT,
                    null,
                    new UnaryOpNode("IS_NOT_EMPTY", new PathNode("material.name")),
                    new PathNode("material.name"),
                    null,
                    "Name is required",
                    10,
                    true
            );

            // ASSERT R5 (priority 5): status IS NOT EMPTY
            RuleNode r5 = new RuleNode(
                    "R5", "Status required",
                    RuleNode.RuleType.ASSERT,
                    null,
                    new UnaryOpNode("IS_NOT_EMPTY", new PathNode("material.status")),
                    new PathNode("material.status"),
                    null,
                    "Status is required",
                    5,
                    true
            );

            RuleEngine engine = RuleEngine.compile(List.of(r10, r5));
            RuleResult result = engine.execute(createContext(data));

            assertEquals(2, result.errors().size());
            // R5 (priority 5) runs first, then R10 (priority 10)
            assertEquals("R5", result.errors().get(0).ruleCode());
            assertEquals("R10", result.errors().get(1).ruleCode());
        }
    }

    // ---------------------------------------------------------------
    // Test 12: Full pipeline (R1-R6)
    // ---------------------------------------------------------------

    @Nested
    @DisplayName("Test 12: Full pipeline - R1 through R6 with realistic data")
    class FullPipeline {

        @Test
        @DisplayName("Full pipeline: SET phase enriches, ASSERT phase validates")
        void fullPipeline() {
            Map<String, Object> data = createMaterialData();

            // R1 (SET, p1): IF material.status IS EMPTY THEN SET material.status = "NEW"
            RuleNode r1 = new RuleNode(
                    "R1", "Set default status",
                    RuleNode.RuleType.SET,
                    null,
                    new UnaryOpNode("IS_EMPTY", new PathNode("material.status")),
                    new PathNode("material.status"),
                    new LiteralNode("NEW", LiteralNode.LiteralType.STRING),
                    null,
                    1,
                    true
            );

            // R2 (SET, p2): IF material.org IS EMPTY THEN SET material.org = PARAM("orgId")
            RuleNode r2 = new RuleNode(
                    "R2", "Set org from param",
                    RuleNode.RuleType.SET,
                    null,
                    new UnaryOpNode("IS_EMPTY", new PathNode("material.org")),
                    new PathNode("material.org"),
                    new FunctionCallNode("PARAM", List.of(new LiteralNode("orgId", LiteralNode.LiteralType.STRING))),
                    null,
                    2,
                    true
            );

            // R3 (SET, p3): IF material.taxRate IS EMPTY THEN SET material.taxRate = CASE(...)
            CaseNode caseExpr = new CaseNode(
                    List.of(
                            new CaseNode.CaseWhenClause(
                                    new BinaryOpNode(new PathNode("material.type"), "=", new LiteralNode("RAW", LiteralNode.LiteralType.STRING)),
                                    new LiteralNode(13, LiteralNode.LiteralType.NUMBER)
                            ),
                            new CaseNode.CaseWhenClause(
                                    new BinaryOpNode(new PathNode("material.type"), "=", new LiteralNode("FINISHED", LiteralNode.LiteralType.STRING)),
                                    new LiteralNode(9, LiteralNode.LiteralType.NUMBER)
                            )
                    ),
                    Optional.of(new LiteralNode(6, LiteralNode.LiteralType.NUMBER))
            );
            RuleNode r3 = new RuleNode(
                    "R3", "Set tax rate by type",
                    RuleNode.RuleType.SET,
                    null,
                    new UnaryOpNode("IS_EMPTY", new PathNode("material.taxRate")),
                    new PathNode("material.taxRate"),
                    caseExpr,
                    null,
                    3,
                    true
            );

            // R4 (ASSERT, p4): material.name IS NOT EMPTY -> should PASS (name = "Bolt")
            RuleNode r4 = new RuleNode(
                    "R4", "Name required",
                    RuleNode.RuleType.ASSERT,
                    null,
                    new UnaryOpNode("IS_NOT_EMPTY", new PathNode("material.name")),
                    new PathNode("material.name"),
                    null,
                    "Material name is required",
                    4,
                    true
            );

            // R5 (ASSERT, p5): material.startDate <= material.endDate -> should PASS
            RuleNode r5 = new RuleNode(
                    "R5", "Date range valid",
                    RuleNode.RuleType.ASSERT,
                    null,
                    new BinaryOpNode(new PathNode("material.startDate"), "<=", new PathNode("material.endDate")),
                    new PathNode("material.startDate"),
                    null,
                    "Start date must be before or equal to end date",
                    5,
                    true
            );

            // R6 (ASSERT, p6): material.status IS NOT EMPTY -> should PASS (set by R1)
            RuleNode r6 = new RuleNode(
                    "R6", "Status required after enrichment",
                    RuleNode.RuleType.ASSERT,
                    null,
                    new UnaryOpNode("IS_NOT_EMPTY", new PathNode("material.status")),
                    new PathNode("material.status"),
                    null,
                    "Material status is required",
                    6,
                    true
            );

            RuleEngine engine = RuleEngine.compile(List.of(r1, r2, r3, r4, r5, r6));
            RuleContext ctx = createContext(data).withParam("orgId", "ORG001");
            RuleResult result = engine.execute(ctx);

            // Verify SET results
            @SuppressWarnings("unchecked")
            Map<String, Object> material = (Map<String, Object>) result.data().get("material");
            assertEquals("NEW", material.get("status"), "R1 should set status to NEW");
            assertEquals("ORG001", material.get("org"), "R2 should set org to ORG001");
            assertEquals(13, material.get("taxRate"), "R3 should set taxRate to 13 for RAW type");

            // Verify ASSERT results - all should pass
            assertFalse(result.hasErrors(), "All assertions should pass in full pipeline");
        }

        @Test
        @DisplayName("Full pipeline with validation failure")
        void fullPipelineWithFailure() {
            Map<String, Object> data = createMaterialData();
            ((Map<String, Object>) data.get("material")).put("startDate", "2025-06-01");
            ((Map<String, Object>) data.get("material")).put("endDate", "2024-01-01");

            // R5 (ASSERT, p5): material.startDate <= material.endDate -> should FAIL
            RuleNode r5 = new RuleNode(
                    "R5", "Date range valid",
                    RuleNode.RuleType.ASSERT,
                    null,
                    new BinaryOpNode(new PathNode("material.startDate"), "<=", new PathNode("material.endDate")),
                    new PathNode("material.startDate"),
                    null,
                    "Start date must be before or equal to end date",
                    5,
                    true
            );

            RuleEngine engine = RuleEngine.compile(List.of(r5));
            RuleResult result = engine.execute(createContext(data));

            assertTrue(result.hasBlockingErrors());
            assertEquals("R5", result.errors().get(0).ruleCode());
        }
    }

    // ---------------------------------------------------------------
    // Edge cases
    // ---------------------------------------------------------------

    @Nested
    @DisplayName("Edge cases")
    class EdgeCases {

        @Test
        @DisplayName("Empty rule list should return data unchanged")
        void emptyRuleList() {
            Map<String, Object> data = createMaterialData();

            RuleEngine engine = RuleEngine.compile(List.of());
            RuleResult result = engine.execute(createContext(data));

            assertFalse(result.hasErrors());
            assertSame(data, result.data());
        }

        @Test
        @DisplayName("SET rule with no condition always applies")
        void setRuleNoConditionAlwaysApplies() {
            Map<String, Object> data = createMaterialData();

            // SET with no condition (condition = null) should always apply
            RuleNode rule = new RuleNode(
                    "RX", "Always set",
                    RuleNode.RuleType.SET,
                    null,
                    null,  // no condition
                    new PathNode("material.status"),
                    new LiteralNode("ALWAYS", LiteralNode.LiteralType.STRING),
                    null,
                    1,
                    true
            );

            RuleEngine engine = RuleEngine.compile(List.of(rule));
            RuleResult result = engine.execute(createContext(data));

            @SuppressWarnings("unchecked")
            Map<String, Object> material = (Map<String, Object>) result.data().get("material");
            assertEquals("ALWAYS", material.get("status"));
        }

        @Test
        @DisplayName("ASSERT rule with null condition should not produce error")
        void assertWithNullConditionNoError() {
            Map<String, Object> data = createMaterialData();

            // ASSERT with null condition - no error should be produced
            // because there is no condition to evaluate as false
            RuleNode rule = new RuleNode(
                    "RX", "No condition assert",
                    RuleNode.RuleType.ASSERT,
                    null,
                    null,  // no condition
                    new PathNode("material.name"),
                    null,
                    "Should not trigger",
                    1,
                    true
            );

            RuleEngine engine = RuleEngine.compile(List.of(rule));
            RuleResult result = engine.execute(createContext(data));

            assertFalse(result.hasErrors(), "ASSERT with null condition should not produce error");
        }

        @Test
        @DisplayName("Multiple SET rules chain results")
        void multipleSetRulesChain() {
            Map<String, Object> data = createMaterialData();

            // R1: SET material.status = "DRAFT" (priority 1)
            RuleNode r1 = new RuleNode(
                    "R1", "Set draft",
                    RuleNode.RuleType.SET,
                    null,
                    null,
                    new PathNode("material.status"),
                    new LiteralNode("DRAFT", LiteralNode.LiteralType.STRING),
                    null,
                    1,
                    true
            );

            // R2: IF material.status = "DRAFT" THEN SET material.status = "REVIEW" (priority 2)
            RuleNode r2 = new RuleNode(
                    "R2", "Set review",
                    RuleNode.RuleType.SET,
                    null,
                    new BinaryOpNode(new PathNode("material.status"), "=", new LiteralNode("DRAFT", LiteralNode.LiteralType.STRING)),
                    new PathNode("material.status"),
                    new LiteralNode("REVIEW", LiteralNode.LiteralType.STRING),
                    null,
                    2,
                    true
            );

            RuleEngine engine = RuleEngine.compile(List.of(r1, r2));
            RuleResult result = engine.execute(createContext(data));

            @SuppressWarnings("unchecked")
            Map<String, Object> material = (Map<String, Object>) result.data().get("material");
            assertEquals("REVIEW", material.get("status"),
                    "R1 sets DRAFT, then R2 sees DRAFT and upgrades to REVIEW");
        }
    }
}
