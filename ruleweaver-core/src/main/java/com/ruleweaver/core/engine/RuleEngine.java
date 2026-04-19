package com.ruleweaver.core.engine;

import com.ruleweaver.core.compiler.CompiledRule;
import com.ruleweaver.core.compiler.CompiledScope;
import com.ruleweaver.core.compiler.RuleCompiler;
import com.ruleweaver.core.context.RuleContext;
import com.ruleweaver.core.context.RuleResult;
import com.ruleweaver.core.context.ValidationError;
import com.ruleweaver.core.function.FunctionRegistry;
import com.ruleweaver.core.model.RuleNode;

import java.util.Comparator;
import java.util.List;
import java.util.Map;

/**
 * Execution engine for compiled rules.
 *
 * <p>Rules are split into two phases:
 * <ol>
 *   <li><b>SET phase</b> — enrichment rules that modify data fields</li>
 *   <li><b>ASSERT phase</b> — validation rules that check data and collect errors</li>
 * </ol>
 *
 * <p>Within each phase, rules execute in ascending priority order (lower number = higher priority).
 * Only enabled rules are executed.
 */
public class RuleEngine {

    private final List<CompiledRule> setRules;    // sorted by priority ascending
    private final List<CompiledRule> assertRules; // sorted by priority ascending

    private RuleEngine(List<CompiledRule> setRules, List<CompiledRule> assertRules) {
        this.setRules = setRules;
        this.assertRules = assertRules;
    }

    /**
     * Compile rules into an engine instance using a default function registry.
     *
     * @param rules the rule definitions to compile
     * @return a new RuleEngine ready for execution
     */
    public static RuleEngine compile(List<RuleNode> rules) {
        return compile(rules, new FunctionRegistry());
    }

    /**
     * Compile rules into an engine instance using the given function registry.
     *
     * @param rules            the rule definitions to compile
     * @param functionRegistry the function registry for resolving function calls
     * @return a new RuleEngine ready for execution
     */
    public static RuleEngine compile(List<RuleNode> rules, FunctionRegistry functionRegistry) {
        RuleCompiler compiler = new RuleCompiler(functionRegistry);
        List<CompiledRule> compiled = compiler.compile(rules);

        // Split into SET and ASSERT, sort each by priority ascending
        List<CompiledRule> setRules = compiled.stream()
                .filter(r -> r.type() == RuleNode.RuleType.SET && r.enabled())
                .sorted(Comparator.comparingInt(CompiledRule::priority))
                .toList();

        List<CompiledRule> assertRules = compiled.stream()
                .filter(r -> r.type() == RuleNode.RuleType.ASSERT && r.enabled())
                .sorted(Comparator.comparingInt(CompiledRule::priority))
                .toList();

        return new RuleEngine(setRules, assertRules);
    }

    /**
     * Execute all rules against the given context.
     *
     * <p>Phase 1: SET rules (enrich data)
     * <br>Phase 2: ASSERT rules (validate data)
     *
     * @param ctx the rule context containing data and parameters
     * @return RuleResult with enriched data and any validation errors
     */
    public RuleResult execute(RuleContext ctx) {
        // Phase 1: SET rules
        for (CompiledRule rule : setRules) {
            executeRule(rule, ctx);
        }

        // Phase 2: ASSERT rules
        for (CompiledRule rule : assertRules) {
            executeRule(rule, ctx);
        }

        return new RuleResult(ctx.data(), ctx.errors());
    }

    /**
     * Execute a single compiled rule, handling FOR EACH scope if present.
     */
    private void executeRule(CompiledRule rule, RuleContext ctx) {
        CompiledScope scope = rule.scope();
        if (scope != null && scope.forEach()) {
            // FOR EACH: iterate over the collection at scope path
            Object collection = scope.path().resolve(ctx.data());
            if (collection instanceof List) {
                for (Object item : (List<?>) collection) {
                    if (item instanceof Map) {
                        @SuppressWarnings("unchecked")
                        Map<String, Object> itemMap = (Map<String, Object>) item;
                        RuleContext childCtx = ctx.createChild(itemMap, scope.path().originalPath());
                        applyRule(rule, childCtx);
                    }
                }
            }
        } else {
            applyRule(rule, ctx);
        }
    }

    /**
     * Apply a single rule to the given context.
     *
     * <p>For SET rules: evaluate condition, if true evaluate expression and set at target.
     * <br>For ASSERT rules: evaluate condition, if false collect an error.
     */
    private void applyRule(CompiledRule rule, RuleContext ctx) {
        switch (rule.type()) {
            case SET -> {
                // Check condition (if null, always apply)
                if (rule.condition() == null || rule.condition().test(ctx)) {
                    Object value = rule.expression().apply(ctx);
                    // Set value at target path
                    String targetPath = rule.target().originalPath();
                    ctx.set(targetPath, value);
                }
            }
            case ASSERT -> {
                // Check condition — if FALSE, collect error
                if (rule.condition() != null && !rule.condition().test(ctx)) {
                    ctx.addError(new ValidationError(
                            rule.code(),
                            rule.target() != null ? rule.target().originalPath() : "",
                            rule.errorMessage(),
                            ValidationError.Severity.ERROR
                    ));
                }
            }
        }
    }
}
