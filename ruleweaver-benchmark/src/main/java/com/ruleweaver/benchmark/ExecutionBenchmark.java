package com.ruleweaver.benchmark;

import com.ruleweaver.core.context.RuleContext;
import com.ruleweaver.core.context.RuleResult;
import com.ruleweaver.core.engine.RuleEngine;
import com.ruleweaver.core.model.RuleNode;
import org.openjdk.jmh.annotations.*;
import org.openjdk.jmh.infra.Blackhole;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/**
 * Benchmarks the execution phase of RuleWeaver.
 * <p>
 * The engine is compiled once per trial; each iteration creates a fresh
 * {@link RuleContext} and executes all compiled rules.
 * <p>
 * Measures throughput (ops/s) and average latency (ms/op) for:
 * <ul>
 *   <li>{@code execute_200_set} — 200 SET rules on flat data</li>
 *   <li>{@code execute_200_assert} — 200 ASSERT rules on flat data</li>
 *   <li>{@code execute_400_mixed} — 200 SET + 200 ASSERT on flat data</li>
 *   <li>{@code execute_200_foreach_10items} — FOR EACH with 10 array elements</li>
 *   <li>{@code execute_200_foreach_50items} — FOR EACH with 50 array elements</li>
 *   <li>{@code execute_400_mixed_withParams} — PARAM() function calls active</li>
 *   <li>{@code execute_1000_mixed} — stress test with 1000 rules</li>
 * </ul>
 */
@BenchmarkMode({Mode.AverageTime, Mode.Throughput})
@OutputTimeUnit(TimeUnit.MICROSECONDS)
@State(Scope.Benchmark)
@Warmup(iterations = 3, time = 1)
@Measurement(iterations = 5, time = 1)
@Fork(value = 1, jvmArgs = {"-Xms512m", "-Xmx512m"})
public class ExecutionBenchmark {

    @Param({"200"})
    int ruleCount;

    // Pre-compiled engines
    private RuleEngine setEngine;
    private RuleEngine assertEngine;
    private RuleEngine mixedEngine;
    private RuleEngine forEachEngine;
    private RuleEngine largeEngine;

    // Data templates (cloned per iteration to avoid mutation)
    private Map<String, Object> flatDataTemplate;
    private Map<String, Object> nestedData10Template;
    private Map<String, Object> nestedData50Template;
    private Map<String, Object> paramsTemplate;
    private Map<String, Object> largeDataTemplate;
    private Map<String, Object> largeParamsTemplate;

    @Setup(Level.Trial)
    public void setup() {
        // Generate and compile rule sets
        List<RuleNode> setRules = RuleFactory.generateSetRules(ruleCount);
        List<RuleNode> assertRules = RuleFactory.generateAssertRules(ruleCount);

        List<RuleNode> mixedRules = new ArrayList<>(setRules);
        mixedRules.addAll(assertRules);

        List<RuleNode> forEachRules = RuleFactory.generateForEachRules(100, 100);

        List<RuleNode> set600 = RuleFactory.generateSetRules(600);
        List<RuleNode> assert400 = RuleFactory.generateAssertRules(400);
        List<RuleNode> largeRules = new ArrayList<>(set600);
        largeRules.addAll(assert400);

        setEngine = RuleEngine.compile(setRules);
        assertEngine = RuleEngine.compile(assertRules);
        mixedEngine = RuleEngine.compile(mixedRules);
        forEachEngine = RuleEngine.compile(forEachRules);
        largeEngine = RuleEngine.compile(largeRules);

        // Generate data templates
        flatDataTemplate = RuleFactory.generateFlatData(ruleCount);
        nestedData10Template = RuleFactory.generateNestedData(50, 10);
        nestedData50Template = RuleFactory.generateNestedData(50, 50);
        paramsTemplate = RuleFactory.generateParams(ruleCount);

        // Large benchmark needs 600 fields and corresponding params
        largeDataTemplate = RuleFactory.generateFlatData(600);
        largeParamsTemplate = RuleFactory.generateParams(600);
    }

    /**
     * Deep-clone a Map<String, Object> for safe per-iteration use.
     */
    @SuppressWarnings("unchecked")
    private static Map<String, Object> cloneData(Map<String, Object> source) {
        Map<String, Object> copy = new java.util.LinkedHashMap<>(source.size());
        for (Map.Entry<String, Object> entry : source.entrySet()) {
            Object val = entry.getValue();
            if (val instanceof List) {
                List<Object> listCopy = new ArrayList<>(((List<?>) val).size());
                for (Object item : (List<?>) val) {
                    if (item instanceof Map) {
                        listCopy.add(new java.util.LinkedHashMap<>((Map<String, Object>) item));
                    } else {
                        listCopy.add(item);
                    }
                }
                copy.put(entry.getKey(), listCopy);
            } else if (val instanceof Map) {
                copy.put(entry.getKey(), new java.util.LinkedHashMap<>((Map<String, Object>) val));
            } else {
                copy.put(entry.getKey(), val);
            }
        }
        return copy;
    }

    /**
     * Create a fresh context with cloned flat data.
     */
    private RuleContext freshFlatContext() {
        return RuleContext.of(cloneData(flatDataTemplate));
    }

    /**
     * Create a fresh context with cloned flat data and PARAM values.
     */
    private RuleContext freshFlatContextWithParams() {
        RuleContext ctx = RuleContext.of(cloneData(flatDataTemplate));
        paramsTemplate.forEach(ctx::withParam);
        return ctx;
    }

    /**
     * Create a fresh context with cloned nested data.
     */
    private RuleContext freshNestedContext(Map<String, Object> template) {
        return RuleContext.of(cloneData(template));
    }

    // ---- Execution benchmarks ----

    @Benchmark
    public void execute_200_set(Blackhole bh) {
        RuleContext ctx = freshFlatContextWithParams();
        RuleResult result = setEngine.execute(ctx);
        bh.consume(result);
    }

    @Benchmark
    public void execute_200_assert(Blackhole bh) {
        RuleContext ctx = freshFlatContext();
        RuleResult result = assertEngine.execute(ctx);
        bh.consume(result);
    }

    @Benchmark
    public void execute_400_mixed(Blackhole bh) {
        RuleContext ctx = freshFlatContextWithParams();
        RuleResult result = mixedEngine.execute(ctx);
        bh.consume(result);
    }

    @Benchmark
    public void execute_200_foreach_10items(Blackhole bh) {
        RuleContext ctx = freshNestedContext(nestedData10Template);
        RuleResult result = forEachEngine.execute(ctx);
        bh.consume(result);
    }

    @Benchmark
    public void execute_200_foreach_50items(Blackhole bh) {
        RuleContext ctx = freshNestedContext(nestedData50Template);
        RuleResult result = forEachEngine.execute(ctx);
        bh.consume(result);
    }

    @Benchmark
    public void execute_1000_mixed(Blackhole bh) {
        RuleContext ctx = RuleContext.of(cloneData(largeDataTemplate));
        largeParamsTemplate.forEach(ctx::withParam);
        RuleResult result = largeEngine.execute(ctx);
        bh.consume(result);
    }
}
