# RuleWeaver 性能分析报告

## 执行流程

### 整体模型

```
compile() 阶段（一次性）
    N 条 RuleNode → 遍历编译 → 分组为 setRules[] + assertRules[] → 按 priority 排序

execute() 阶段（每次请求）
    for rule in setRules:    executeRule(rule, ctx)    // 阶段1：填充
    for rule in assertRules: executeRule(rule, ctx)    // 阶段2：校验
```

逐条顺序执行，两阶段串行管道。没有短路，没有跳过，每条规则都会被访问。

## 时间复杂度

假设：
- **R** = 规则总数
- **D** = 数据对象嵌套深度（路径段数）
- **A** = 数组元素个数（FOR EACH）
- **K** = FOR EACH 规则条数

| 场景 | 复杂度 |
|------|--------|
| 全部普通规则 | O(R × D) |
| 含 K 条 FOR EACH 规则 | O(R × D + K × A × D) |
| 最坏情况（全 FOR EACH） | O(R × A × D) |

## 已有优化

| 优化 | 效果 |
|------|------|
| AST → Lambda 编译 | 避免运行时 AST 遍历 |
| CompiledPath 预编译 token | scope 路径使用预编译 token |
| SET/ASSERT 分组 + priority 排序 | 编译时排序，运行时无排序开销 |
| disabled 规则过滤 | 编译时剔除，运行时零开销 |
| Lambda 闭包捕获字面量 | "NEW" 等常量不重复解析 |

## 已知性能问题

### 1. 路径每次 split（已修复）

**位置**: `RuleCompiler` 编译 PathNode 时调用 `ctx.get(pathStr)`

**问题**: 编译器编译出的 Lambda 内部使用 `RuleContext.get()`，每次执行都 `String.split("\\.")` + 正则匹配。

**修复**: 编译期生成 `CompiledPath`，Lambda 内调用 `compiledPath.resolve(ctx.data())`。

### 2. 无规则索引

**位置**: `RuleEngine.execute()`

**问题**: 所有规则全量遍历，即使某字段无变化。

**建议**: 按 target path 建索引 `Map<String, List<CompiledRule>>`，脏字段驱动。

### 3. FOR EACH scope 路径重复 resolve

**位置**: `RuleEngine.java` executeRule()

**问题**: 同一个 scope 路径，每条规则都 resolve 一次。

**建议**: 按 scope 分组，一次 resolve 复用。

### 4. 无 failFast 模式

**位置**: ASSERT 阶段

**问题**: 第一条校验失败后仍执行全部规则。

**建议**: 可选 failFast 模式。
