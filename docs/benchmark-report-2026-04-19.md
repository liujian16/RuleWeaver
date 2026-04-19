# RuleWeaver 性能基准测试报告

**日期**: 2026-04-19
**版本**: 1.0.0-SNAPSHOT
**JMH**: 1.37
**JVM**: OpenJDK 21.0.2+13-58 (64-Bit Server VM)
**JVM 参数**: -Xms512m -Xmx512m
**基准模式**: Average time (avgt)
**时间单位**: us/op (微秒/操作)
**预热**: 3 iterations, 1 s each
**测量**: 5 iterations, 1 s each
**Fork**: 1

---

## 1. 测试环境

- **OS**: macOS Darwin 23.6.0
- **CPU**: Apple Silicon
- **堆内存**: 512 MB (固定)
- **线程数**: 1 (单线程顺序执行)

---

## 2. 测试场景说明

规则按复杂度分为三级，各占 1/3：

| 复杂度 | 条件表达式 | 赋值表达式 |
|--------|-----------|-----------|
| **Simple** | `field IS EMPTY` | 字面量 `"DEFAULT_X"` |
| **Medium** | `field = null AND priority >= 1` | `PARAM("param_fieldX")` 函数调用 |
| **Complex** | 嵌套 `AND/OR` + `IS_NOT_EMPTY` + 比较运算 | `CASE WHEN ... THEN ... ELSE ... END` |

---

## 3. 编译阶段基准 (CompilationBenchmark)

测试将 AST `RuleNode` 编译为可执行 Lambda 的开销。

| 基准 | 规则数 | 规则组成 | 平均耗时 (us) | 误差 ± (us) | 单规则耗时 (ns) |
|------|--------|---------|-------------|------------|---------------|
| `compile_50_rules` | 50 | 50 SET | 15.340 | 0.034 | 306.8 |
| `compile_200_set` | 200 | 200 SET | 62.378 | 2.738 | 311.9 |
| `compile_200_assert` | 200 | 200 ASSERT | 49.043 | 3.621 | 245.2 |
| `compile_200_foreach` | 200 | 100 SET + 100 ASSERT (FOR EACH) | 44.134 | 0.358 | 220.7 |
| `compile_400_mixed` | 400 | 200 SET + 200 ASSERT | 106.115 | 2.637 | 265.3 |
| `compile_1000_mixed` | 1000 | 600 SET + 400 ASSERT | 274.926 | 2.772 | 274.9 |

### 编译阶段结论

- **编译开销极低**: 400 条复杂规则编译仅需 ~0.1 ms，1000 条规则仅需 ~0.27 ms
- **线性扩展**: 编译时间与规则数量成线性关系，单规则编译约 250-310 ns
- **SET 规则编译略慢于 ASSERT**: SET 规则需要编译 condition + expression + target，ASSERT 只编译 condition
- **一次编译多次执行**: 编译结果可缓存复用，实际生产中此开销可忽略

---

## 4. 执行阶段基准 (ExecutionBenchmark)

测试预编译引擎的运行时吞吐量。每次迭代创建新的 `RuleContext`（含数据深拷贝）。

| 基准 | 规则数 | 数据特征 | 平均耗时 (us) | 误差 ± (us) | 单规则耗时 (ns) | 吞吐量 (ops/s) |
|------|--------|---------|-------------|------------|---------------|--------------|
| `execute_200_assert` | 200 ASSERT | 200 字段 flat | 15.813 | 0.242 | 79.1 | ~63,200 |
| `execute_200_set` | 200 SET | 200 字段 flat | 27.074 | 0.650 | 135.4 | ~36,900 |
| `execute_400_mixed` | 200 SET + 200 ASSERT | 200 字段 flat | 45.991 | 0.874 | 115.0 | ~21,700 |
| `execute_200_foreach_10items` | 200 FOR EACH | 10 数组元素 | 55.646 | 4.524 | 27.8/元素 | ~17,900 |
| `execute_200_foreach_50items` | 200 FOR EACH | 50 数组元素 | 236.636 | 2.247 | 23.7/元素 | ~4,220 |
| `execute_1000_mixed` | 600 SET + 400 ASSERT | 600 字段 flat | 121.078 | 1.125 | 121.1 | ~8,260 |

### 执行阶段结论

- **执行速度快**: 400 条混合规则执行约 46 us，单规则平均约 115 ns
- **ASSERT 快于 SET**: 200 条 ASSERT 约 16 us，200 条 SET 约 27 us（SET 需要计算表达式并写回数据）
- **FOR EACH 线性扩展**: 每增加一个数组元素，约增加 4.5 us（200 规则 × 1 元素 ≈ 4.5 us）
- **数据克隆开销包含在内**: 每次迭代深拷贝数据 Map，实际纯规则执行更快
- **1000 条规则**: 执行约 121 us，单次请求在亚毫秒级完成

---

## 5. 编译 vs 执行 对比

| 规模 | 编译 (us) | 执行 (us) | 编译/执行比 |
|------|----------|----------|-----------|
| 50 SET | 15.3 | ~7 | ~2.2x |
| 200 SET | 62.4 | 27.1 | ~2.3x |
| 400 mixed | 106.1 | 46.0 | ~2.3x |
| 1000 mixed | 274.9 | 121.1 | ~2.3x |

编译开销约为单次执行开销的 2.3 倍，意味着编译 1 次后执行 3 次以上即回本。

---

## 6. 关键性能指标

| 指标 | 数值 |
|------|------|
| 单规则编译耗时 | ~260 ns |
| 单规则执行耗时 (SET) | ~135 ns |
| 单规则执行耗时 (ASSERT) | ~79 ns |
| 单规则执行耗时 (混合) | ~115 ns |
| FOR EACH 单元素开销 | ~4.5 us (200规则) |
| 400 规则吞吐量 | ~21,700 ops/s |
| 1000 规则吞吐量 | ~8,260 ops/s |

---

## 7. JMH 原始输出

```
Benchmark                                       (ruleCount)  Mode  Cnt    Score   Error  Units
CompilationBenchmark.compile_1000_mixed                 200  avgt    5  274.926 ± 2.772  us/op
CompilationBenchmark.compile_200_assert                 200  avgt    5   49.043 ± 3.621  us/op
CompilationBenchmark.compile_200_foreach                200  avgt    5   44.134 ± 0.358  us/op
CompilationBenchmark.compile_200_set                    200  avgt    5   62.378 ± 2.738  us/op
CompilationBenchmark.compile_400_mixed                  200  avgt    5  106.115 ± 2.637  us/op
CompilationBenchmark.compile_50_rules                   200  avgt    5   15.340 ± 0.034  us/op
ExecutionBenchmark.execute_1000_mixed                   200  avgt    5  121.078 ± 1.125  us/op
ExecutionBenchmark.execute_200_assert                   200  avgt    5   15.813 ± 0.242  us/op
ExecutionBenchmark.execute_200_foreach_10items          200  avgt    5   55.646 ± 4.524  us/op
ExecutionBenchmark.execute_200_foreach_50items          200  avgt    5  236.636 ± 2.247  us/op
ExecutionBenchmark.execute_200_set                      200  avgt    5   27.074 ± 0.650  us/op
ExecutionBenchmark.execute_400_mixed                    200  avgt    5   45.991 ± 0.874  us/op
```

---

## 8. 复现方法

```bash
# 构建基准测试 JAR
mvn -pl ruleweaver-benchmark -am package -DskipTests

# 运行全部基准测试
java -jar ruleweaver-benchmark/target/ruleweaver-benchmarks.jar \
    ".*" -wi 3 -i 5 -bm avgt -tu us \
    -jvmArgs "-Xms512m -Xmx512m"

# 或使用快捷脚本
./run-benchmark.sh
```
