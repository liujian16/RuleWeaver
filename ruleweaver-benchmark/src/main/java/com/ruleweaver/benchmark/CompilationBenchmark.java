package com.ruleweaver.benchmark;

import com.ruleweaver.core.engine.RuleEngine;
import com.ruleweaver.core.model.RuleNode;
import org.openjdk.jmh.annotations.*;
import org.openjdk.jmh.infra.Blackhole;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * Benchmarks the compilation phase of RuleWeaver.
 * <p>
 * Measures the overhead of transforming AST {@link RuleNode} definitions
 * into executable lambdas via {@link RuleCompiler}.
 * <p>
 * Scenarios:
 * <ul>
 *   <li>{@code compile_200_set} — 200 SET rules, mixed complexity</li>
 *   <li>{@code compile_200_assert} — 200 ASSERT rules, mixed complexity</li>
 *   <li>{@code compile_400_mixed} — 200 SET + 200 ASSERT combined</li>
 *   <li>{@code compile_200_foreach} — 200 FOR EACH scoped rules</li>
 *   <li>{@code compile_50_rules} — small set for baseline comparison</li>
 *   <li>{@code compile_1000_mixed} — stress test with 1000 rules</li>
 * </ul>
 */
@BenchmarkMode({Mode.AverageTime, Mode.Throughput})
@OutputTimeUnit(TimeUnit.MILLISECONDS)
@State(Scope.Benchmark)
@Warmup(iterations = 3, time = 1)
@Measurement(iterations = 5, time = 1)
@Fork(value = 1, jvmArgs = {"-Xms512m", "-Xmx512m"})
public class CompilationBenchmark {

    @Param({"200"})
    int ruleCount;

    private List<RuleNode> setRules;
    private List<RuleNode> assertRules;
    private List<RuleNode> mixedRules;
    private List<RuleNode> forEachRules;
    private List<RuleNode> smallRules;
    private List<RuleNode> largeRules;

    @Setup(Level.Trial)
    public void setup() {
        setRules = RuleFactory.generateSetRules(ruleCount);
        assertRules = RuleFactory.generateAssertRules(ruleCount);

        mixedRules = new ArrayList<>(setRules);
        mixedRules.addAll(assertRules);

        forEachRules = RuleFactory.generateForEachRules(100, 100);

        smallRules = RuleFactory.generateSetRules(50);

        // Generate 600 SET + 400 ASSERT for 1000 total
        List<RuleNode> set600 = RuleFactory.generateSetRules(600);
        List<RuleNode> assert400 = RuleFactory.generateAssertRules(400);
        largeRules = new ArrayList<>(set600);
        largeRules.addAll(assert400);
    }

    // ---- Compilation benchmarks ----

    @Benchmark
    public void compile_200_set(Blackhole bh) {
        bh.consume(RuleEngine.compile(setRules));
    }

    @Benchmark
    public void compile_200_assert(Blackhole bh) {
        bh.consume(RuleEngine.compile(assertRules));
    }

    @Benchmark
    public void compile_400_mixed(Blackhole bh) {
        bh.consume(RuleEngine.compile(mixedRules));
    }

    @Benchmark
    public void compile_200_foreach(Blackhole bh) {
        bh.consume(RuleEngine.compile(forEachRules));
    }

    @Benchmark
    public void compile_50_rules(Blackhole bh) {
        bh.consume(RuleEngine.compile(smallRules));
    }

    @Benchmark
    public void compile_1000_mixed(Blackhole bh) {
        bh.consume(RuleEngine.compile(largeRules));
    }
}
