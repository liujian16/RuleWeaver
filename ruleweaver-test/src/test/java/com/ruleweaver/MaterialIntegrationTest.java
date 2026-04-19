package com.ruleweaver;

import com.ruleweaver.core.context.RuleContext;
import com.ruleweaver.core.context.RuleResult;
import com.ruleweaver.core.context.ValidationError;
import com.ruleweaver.core.engine.RuleEngine;
import com.ruleweaver.core.model.RuleNode;
import com.ruleweaver.loader.CsvRuleSource;
import org.junit.jupiter.api.*;

import java.nio.file.*;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class MaterialIntegrationTest {

    private static final Path CSV_PATH =
            Paths.get("src/test/resources/rules/material-rules.csv");

    private List<RuleNode> rules;
    private RuleEngine engine;

    @BeforeEach
    void setUp() {
        CsvRuleSource source = new CsvRuleSource(CSV_PATH);
        rules = source.load();
        engine = RuleEngine.compile(rules);
    }

    // ------------------------------------------------------------------
    // Helper: build a material data map
    // ------------------------------------------------------------------

    /**
     * Build test data. R1-R5 use scope "material" (non-FOR EACH), so the engine
     * resolves paths like "status", "org", "type" etc. against the root data map.
     * R6 uses "FOR EACH material.units[*]", so the units list must be nested
     * under material.units.
     *
     * Fields not provided as non-null will simply be absent from the map,
     * which the engine treats as null/empty.
     */
    private Map<String, Object> materialData(
            String status, String org, String type, String name,
            Object taxRate, String startDate, String endDate,
            List<Map<String, Object>> units) {

        Map<String, Object> data = new LinkedHashMap<>();
        if (status != null) data.put("status", status);
        if (org != null) data.put("org", org);
        if (type != null) data.put("type", type);
        if (name != null) data.put("name", name);
        if (taxRate != null) data.put("taxRate", taxRate);
        if (startDate != null) data.put("startDate", startDate);
        if (endDate != null) data.put("endDate", endDate);

        // FOR EACH material.units[*] needs this nested structure
        if (units != null) {
            Map<String, Object> material = new LinkedHashMap<>();
            material.put("units", units);
            data.put("material", material);
        }

        return data;
    }

    private RuleResult executeEngine(Map<String, Object> data) {
        return executeEngine(data, Map.of());
    }

    private RuleResult executeEngine(Map<String, Object> data, Map<String, Object> params) {
        RuleContext ctx = RuleContext.of(data);
        params.forEach(ctx::withParam);
        return engine.execute(ctx);
    }

    // ------------------------------------------------------------------
    // 1. Full pipeline - valid material
    // ------------------------------------------------------------------

    @Test
    @DisplayName("Full pipeline - valid material with defaults applied")
    void fullPipeline_validMaterial_defaultsApplied() {
        Map<String, Object> data = materialData(
                null, null, "RAW", "Bolt", null,
                "2024-01-01", "2024-12-31",
                List.of(
                        Map.of("code", "EA"),
                        Map.of("code", "KG")
                )
        );

        RuleResult result = executeEngine(data, Map.of("orgId", "ORG001"));

        // SET rules: defaults should be applied at root level
        assertEquals("NEW", result.data().get("status"), "status should be defaulted to NEW");
        assertEquals("ORG001", result.data().get("org"), "org should be set from PARAM(orgId)");
        assertEquals(13, result.data().get("taxRate"), "taxRate should be 13 for RAW type");

        // ASSERT rules: no validation errors
        assertFalse(result.hasErrors(), "valid material should have no errors");
        assertTrue(result.errors().isEmpty());
    }

    // ------------------------------------------------------------------
    // 2. Full pipeline - validation failure
    // ------------------------------------------------------------------

    @Test
    @DisplayName("Full pipeline - validation failure on name and date")
    void fullPipeline_validationFailure() {
        // name omitted (null) to trigger R4, dates inverted to trigger R5
        Map<String, Object> data = materialData(
                null, null, "RAW", null, null,
                "2024-12-31", "2024-01-01",
                List.of(Map.of("code", "EA"))
        );

        RuleResult result = executeEngine(data, Map.of("orgId", "ORG001"));

        assertTrue(result.hasErrors(), "should have validation errors");
        assertEquals(2, result.errors().size(), "should have 2 errors: name + date");

        List<String> errorMessages = result.errors().stream()
                .map(ValidationError::message).toList();
        assertTrue(errorMessages.contains("名称不能为空"), "should contain name error");
        assertTrue(errorMessages.contains("开始日期不能晚于结束日期"), "should contain date error");
    }

    // ------------------------------------------------------------------
    // 3. Full pipeline - FOR EACH validation
    // ------------------------------------------------------------------

    @Test
    @DisplayName("Full pipeline - FOR EACH unit code validation")
    void fullPipeline_forEachValidation() {
        Map<String, Object> unitWithNullCode = new HashMap<>();
        unitWithNullCode.put("code", null);

        Map<String, Object> data = materialData(
                null, null, "RAW", "Steel", null,
                "2024-01-01", "2024-12-31",
                List.of(
                        Map.of("code", "EA"),
                        unitWithNullCode
                )
        );

        RuleResult result = executeEngine(data, Map.of("orgId", "ORG001"));

        assertTrue(result.hasErrors(), "should have validation errors");
        assertEquals(1, result.errors().size(), "should have 1 error for null unit code");

        ValidationError err = result.errors().getFirst();
        assertEquals("R6", err.ruleCode());
        assertEquals("单位编码不能为空", err.message());
    }

    // ------------------------------------------------------------------
    // 4. Service type material
    // ------------------------------------------------------------------

    @Test
    @DisplayName("Service type material gets taxRate=6")
    void serviceType_taxRateIsSix() {
        Map<String, Object> data = materialData(
                null, null, "SERVICE", "Consulting", null,
                "2024-01-01", "2024-12-31",
                List.of(Map.of("code", "HR"))
        );

        RuleResult result = executeEngine(data, Map.of("orgId", "ORG001"));

        assertEquals(6, result.data().get("taxRate"), "taxRate should be 6 for SERVICE type");
        assertFalse(result.hasErrors());
    }

    // ------------------------------------------------------------------
    // 5. Default type material
    // ------------------------------------------------------------------

    @Test
    @DisplayName("Default (OTHER) type material gets taxRate=0")
    void defaultType_taxRateIsZero() {
        Map<String, Object> data = materialData(
                null, null, "OTHER", "Misc", null,
                "2024-01-01", "2024-12-31",
                List.of(Map.of("code", "PCS"))
        );

        RuleResult result = executeEngine(data, Map.of("orgId", "ORG001"));

        assertEquals(0, result.data().get("taxRate"), "taxRate should be 0 for OTHER type");
        assertFalse(result.hasErrors());
    }

    // ------------------------------------------------------------------
    // 6. Existing values not overwritten
    // ------------------------------------------------------------------

    @Test
    @DisplayName("Existing values not overwritten by SET rules")
    void existingValues_notOverwritten() {
        Map<String, Object> data = materialData(
                "ACTIVE", null, "RAW", "Bolt", null,
                "2024-01-01", "2024-12-31",
                List.of(Map.of("code", "EA"))
        );

        RuleResult result = executeEngine(data, Map.of("orgId", "ORG001"));

        assertEquals("ACTIVE", result.data().get("status"),
                "existing status should not be overwritten to NEW");
        assertFalse(result.hasErrors());
    }

    // ------------------------------------------------------------------
    // 7. Multiple units all valid
    // ------------------------------------------------------------------

    @Test
    @DisplayName("Multiple units all valid - no FOR EACH errors")
    void multipleUnits_allValid() {
        Map<String, Object> data = materialData(
                null, null, "RAW", "Pipe", null,
                "2024-01-01", "2024-12-31",
                List.of(
                        Map.of("code", "EA"),
                        Map.of("code", "KG"),
                        Map.of("code", "M")
                )
        );

        RuleResult result = executeEngine(data, Map.of("orgId", "ORG001"));

        assertFalse(result.hasErrors(),
                "all units have valid codes, should have no errors");
    }

    // ------------------------------------------------------------------
    // 8. Empty units list - no FOR EACH errors
    // ------------------------------------------------------------------

    @Test
    @DisplayName("Empty units list produces no FOR EACH errors")
    void emptyUnits_noForEachErrors() {
        Map<String, Object> data = materialData(
                null, null, "RAW", "Widget", null,
                "2024-01-01", "2024-12-31",
                List.of()
        );

        RuleResult result = executeEngine(data, Map.of("orgId", "ORG001"));

        assertFalse(result.hasErrors(),
                "empty units list should produce no FOR EACH errors");
    }
}
