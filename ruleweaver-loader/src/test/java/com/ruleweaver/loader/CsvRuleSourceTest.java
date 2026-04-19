package com.ruleweaver.loader;

import com.ruleweaver.core.model.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.*;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class CsvRuleSourceTest {

    private static Path resource(String name) {
        return Path.of("src/test/resources", name);
    }

    // -------------------------------------------------------------------------

    @Test
    void loadsSixRulesFromTestCsv() {
        CsvRuleSource source = new CsvRuleSource(resource("test-rules.csv"));
        List<RuleNode> rules = source.load();

        assertEquals(6, rules.size());
    }

    // ---- R1: SET rule with literal expression --------------------------------

    @Test
    void r1_isSetRule() {
        RuleNode r1 = loadRule("test-rules.csv", "R1");

        assertEquals("R1", r1.code());
        assertEquals("Status Default", r1.name());
        assertEquals(RuleNode.RuleType.SET, r1.type());
        assertNotNull(r1.scope());
        assertEquals("material", r1.scope().path());
        assertFalse(r1.scope().forEach());
        assertTrue(r1.condition() instanceof UnaryOpNode);
        assertEquals("IS_EMPTY", ((UnaryOpNode) r1.condition()).operator());
        assertEquals("status", ((PathNode) ((UnaryOpNode) r1.condition()).operand()).path());
        assertEquals("status", r1.target().path());
        assertTrue(r1.expression() instanceof LiteralNode);
        assertEquals("NEW", ((LiteralNode) r1.expression()).value());
        assertEquals(LiteralNode.LiteralType.STRING, ((LiteralNode) r1.expression()).type());
        assertNull(r1.errorMessage());
        assertEquals(1, r1.priority());
        assertTrue(r1.enabled());
    }

    // ---- R2: SET rule with PARAM function ------------------------------------

    @Test
    void r2_paramFunction() {
        RuleNode r2 = loadRule("test-rules.csv", "R2");

        assertEquals("R2", r2.code());
        assertEquals(RuleNode.RuleType.SET, r2.type());
        assertTrue(r2.expression() instanceof FunctionCallNode);
        FunctionCallNode fn = (FunctionCallNode) r2.expression();
        assertEquals("PARAM", fn.name());
        assertEquals(1, fn.arguments().size());
        assertTrue(fn.arguments().getFirst() instanceof LiteralNode);
        assertEquals("orgId", ((LiteralNode) fn.arguments().getFirst()).value());
    }

    // ---- R3: SET rule with CASE expression -----------------------------------

    @Test
    void r3_caseExpression() {
        RuleNode r3 = loadRule("test-rules.csv", "R3");

        assertEquals("R3", r3.code());
        assertEquals(RuleNode.RuleType.SET, r3.type());
        assertTrue(r3.expression() instanceof CaseNode);
        CaseNode caseNode = (CaseNode) r3.expression();
        assertEquals(2, caseNode.whens().size());
        assertTrue(caseNode.elseValue().isPresent());
    }

    // ---- R4: ASSERT rule with IS NOT EMPTY -----------------------------------

    @Test
    void r4_assertIsNotEmpty() {
        RuleNode r4 = loadRule("test-rules.csv", "R4");

        assertEquals("R4", r4.code());
        assertEquals(RuleNode.RuleType.ASSERT, r4.type());
        assertTrue(r4.condition() instanceof UnaryOpNode);
        assertEquals("IS_NOT_EMPTY", ((UnaryOpNode) r4.condition()).operator());
        assertEquals("名称不能为空", r4.errorMessage());
        assertEquals(10, r4.priority());
    }

    // ---- R5: ASSERT rule with comparison -------------------------------------

    @Test
    void r5_assertComparison() {
        RuleNode r5 = loadRule("test-rules.csv", "R5");

        assertEquals("R5", r5.code());
        assertEquals(RuleNode.RuleType.ASSERT, r5.type());
        assertTrue(r5.condition() instanceof BinaryOpNode);
        BinaryOpNode cmp = (BinaryOpNode) r5.condition();
        assertEquals("<=", cmp.operator());
        assertEquals("开始日期不能晚于结束日期", r5.errorMessage());
    }

    // ---- R6: ASSERT rule with FOR EACH scope ---------------------------------

    @Test
    void r6_forEachScope() {
        RuleNode r6 = loadRule("test-rules.csv", "R6");

        assertEquals("R6", r6.code());
        assertEquals(RuleNode.RuleType.ASSERT, r6.type());
        assertNotNull(r6.scope());
        assertTrue(r6.scope().forEach());
        assertEquals("material.units[*]", r6.scope().path());
        assertEquals("单位编码不能为空", r6.errorMessage());
        assertEquals(20, r6.priority());
    }

    // ---- Disabled rules are still loaded -------------------------------------

    @Test
    void disabledRuleIsStillLoaded() {
        CsvRuleSource source = new CsvRuleSource(resource("disabled-rules.csv"));
        List<RuleNode> rules = source.load();

        assertEquals(1, rules.size());
        RuleNode r7 = rules.getFirst();
        assertEquals("R7", r7.code());
        assertFalse(r7.enabled());
    }

    // ---- Minimal/empty optional fields default correctly ---------------------

    @Test
    void minimalRule_defaultsCorrect() {
        CsvRuleSource source = new CsvRuleSource(resource("minimal-rules.csv"));
        List<RuleNode> rules = source.load();

        assertEquals(1, rules.size());
        RuleNode r8 = rules.getFirst();
        assertEquals("R8", r8.code());
        assertEquals(RuleNode.RuleType.SET, r8.type());
        assertNull(r8.scope());
        assertNull(r8.condition());
        assertEquals("status", r8.target().path());
        assertNotNull(r8.expression());
        assertNull(r8.errorMessage());
        assertEquals(0, r8.priority());
        assertTrue(r8.enabled());
    }

    // ---- File not found throws meaningful exception --------------------------

    @Test
    void fileNotFound_throwsException() {
        CsvRuleSource source = new CsvRuleSource(Path.of("nonexistent/file.csv"));
        RuntimeException ex = assertThrows(RuntimeException.class, source::load);
        assertTrue(ex.getMessage().contains("nonexistent") || ex.getMessage().toLowerCase().contains("not found")
                || ex.getMessage().toLowerCase().contains("no such") || ex.getMessage().toLowerCase().contains("missing"));
    }

    // ---- Blank lines and comments are skipped --------------------------------

    @Test
    void blankLinesAndCommentsSkipped(@TempDir Path tempDir) throws IOException {
        Path csv = tempDir.resolve("mixed.csv");
        String content = """
                RuleCode,RuleName,RuleType,Scope,Condition,Target,Expression,ErrorMessage,Priority,Enabled
                # This is a comment

                R1,Status Default,SET,material,status IS EMPTY,status,"NEW",,1,true

                """;
        Files.writeString(csv, content);

        CsvRuleSource source = new CsvRuleSource(csv);
        List<RuleNode> rules = source.load();

        assertEquals(1, rules.size());
        assertEquals("R1", rules.getFirst().code());
    }

    // -------------------------------------------------------------------------
    // Helper
    // -------------------------------------------------------------------------

    private RuleNode loadRule(String csvFile, String code) {
        CsvRuleSource source = new CsvRuleSource(resource(csvFile));
        List<RuleNode> rules = source.load();
        return rules.stream()
                .filter(r -> r.code().equals(code))
                .findFirst()
                .orElseThrow(() -> new AssertionError("Rule " + code + " not found"));
    }
}
