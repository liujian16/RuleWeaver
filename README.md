# RuleWeaver

面向 ERP 业务对象的规则引擎 —— 产品经理用表格定义默认值填充与校验规则，引擎在数据写库前高效执行。

## 设计理念

ERP 业务对象（如物料、订单）结构复杂、嵌套深，写库前需要两类处理：

1. **补充默认值** — 空值填充固定值、取请求参数、依据其他字段计算
2. **校验** — 必填检查、字段间关系约束

传统做法是程序员按产品文档逐条翻译代码。RuleWeaver 将这些规则从代码中抽离，让产品经理用 CSV 表格直接维护，引擎在运行时预编译执行。

## 架构

```
CSV / 表格 DSL
    ↓
CsvRuleSource (加载)
    ↓
ExpressionParser (解析表达式)
    ↓
AST (RuleNode + ExpressionNode)
    ↓
RuleCompiler (编译为 Lambda)
    ↓
RuleEngine (SET 阶段 → ASSERT 阶段)
    ↓
RuleResult (填充后的数据 + 校验错误列表)
```

**核心设计：预编译，而非解释执行。** 规则只编译一次，运行时直接执行 Lambda，无字符串解析开销。

## 项目结构

```
ruleweaver/
├── pom.xml                          # 父 POM (Java 21)
├── ruleweaver-core/                 # 引擎核心
│   └── com.ruleweaver.core
│       ├── model/                   # AST 节点 (sealed interface)
│       ├── parser/                  # 递归下降表达式解析器
│       ├── compiler/                # AST → CompiledRule (Lambda)
│       ├── engine/                  # SET/ASSERT 双阶段执行引擎
│       ├── path/                    # 预编译路径 (FIELD/WILDCARD/INDEX)
│       ├── function/                # 内置函数 + SPI 扩展
│       └── context/                 # RuleContext / RuleResult
├── ruleweaver-loader/               # 规则加载
│   └── com.ruleweaver.loader
│       ├── RuleSource               # 存储无关接口
│       └── CsvRuleSource            # CSV 文件加载器
└── ruleweaver-test/                 # 集成测试
    └── resources/rules/
        └── material-rules.csv       # 物料规则示例
```

## 快速开始

### 环境要求

- Java 21+
- Maven 3.9+

### 构建 & 测试

```bash
mvn test
```

### 基本用法

**1. 编写规则文件** (`rules/material-rules.csv`)

| RuleCode | RuleName | RuleType | Scope | Condition | Target | Expression | ErrorMessage | Priority | Enabled |
|----------|----------|----------|-------|-----------|--------|------------|--------------|----------|---------|
| R1 | 状态默认值 | SET | material | status IS EMPTY | status | "NEW" | | 1 | true |
| R2 | 组织默认值 | SET | material | org IS EMPTY | org | PARAM("orgId") | | 2 | true |
| R3 | 税率默认值 | SET | material | taxRate IS EMPTY | taxRate | CASE WHEN type = "RAW" THEN 13 WHEN type = "SERVICE" THEN 6 ELSE 0 END | | 3 | true |
| R4 | 名称必填 | ASSERT | material | name IS NOT EMPTY | | | 名称不能为空 | 10 | true |
| R5 | 日期校验 | ASSERT | material | startDate <= endDate | | | 开始日期不能晚于结束日期 | 11 | true |
| R6 | 单位编码必填 | ASSERT | FOR EACH material.units[*] | code IS NOT EMPTY | | | 单位编码不能为空 | 20 | true |

**2. 加载、编译、执行**

```java
// 加载规则
RuleSource source = new CsvRuleSource(Path.of("rules/material-rules.csv"));
List<RuleNode> rules = source.load();

// 编译（只做一次）
RuleEngine engine = RuleEngine.compile(rules);

// 构建业务数据
Map<String, Object> material = new HashMap<>();
material.put("type", "RAW");
material.put("name", "螺栓");
// status、org、taxRate 为空，将被 SET 规则填充

Map<String, Object> data = new HashMap<>();
data.put("material", material);

// 执行（每次请求）
RuleContext ctx = RuleContext.of(data).withParam("orgId", "ORG001");
RuleResult result = engine.execute(ctx);

// result.data()   → 填充后的数据 (status="NEW", org="ORG001", taxRate=13)
// result.errors() → 校验错误列表 (List<ValidationError>)
```

## 表达式语法

### 路径

```
status                    ← 相对当前 scope
material.type             ← 绝对路径
material.units[*].code    ← 通配符（数组遍历）
material.units[0].code    ← 数组索引
```

### 字面量

```
"NEW"      字符串
13         整数
3.14       小数
true       布尔
null       空值
```

### 比较 & 逻辑

```
type = "RAW"
startDate <= endDate
a > 0 AND b IS NOT EMPTY
x = 1 OR y = 2
NOT (batchEnabled = true AND stockEnabled = false)
```

### 空值检查

```
status IS EMPTY          ← 为空时为 true
name IS NOT EMPTY        ← 非空时为 true
```

### CASE 表达式

```
CASE
    WHEN type = "RAW" THEN 13
    WHEN type = "SERVICE" THEN 6
    ELSE 0
END
```

### 内置函数

| 函数 | 说明 | 示例 |
|------|------|------|
| `PARAM(key)` | 取请求参数 | `PARAM("orgId")` |
| `NOW()` | 当前时间 | `NOW()` |
| `UUID()` | 生成 UUID | `UUID()` |

### 自定义函数

```java
FunctionRegistry registry = new FunctionRegistry();
registry.register("LOOKUP", (args, ctx) -> {
    String table = (String) args.get(0);
    Object key = args.get(1);
    // 查外部数据源...
    return value;
});

RuleEngine engine = RuleEngine.compile(rules, registry);
```

## CSV 列定义

| 列名 | 必填 | 说明 |
|------|------|------|
| RuleCode | 是 | 规则唯一标识 |
| RuleName | 是 | 规则名称 |
| RuleType | 是 | `SET` 或 `ASSERT` |
| Scope | 否 | 作用范围，`FOR EACH path` 表示遍历数组 |
| Condition | 否 | 生效条件表达式 |
| Target | SET 必填 | 赋值目标路径 |
| Expression | SET 必填 | 赋值表达式 |
| ErrorMessage | ASSERT 必填 | 校验失败时的错误信息 |
| Priority | 否 | 执行顺序（数值越小越先执行，默认 0） |
| Enabled | 是 | `true` / `false` |

## 执行语义

### 双阶段管道

```
Phase 1: SET 规则（按 Priority 升序执行）
    ↓ 填充默认值、计算派生字段
Phase 2: ASSERT 规则（按 Priority 升序执行）
    ↓ 校验数据完整性
结果: RuleResult(data, errors)
```

**SET 阶段在前，确保 ASSERT 阶段能校验到已填充的数据。**

### Scope 执行模型

- **无 Scope / 普通路径**: 规则作用于根数据对象
- **`FOR EACH path`**: 遍历路径指向的数组，对每个元素创建子上下文执行规则

### SET 语义

```
IF Condition == true
THEN Target = Expression
```

条件为空时始终执行。

### ASSERT 语义

```
IF Condition == false
THEN 收集错误 (ruleCode, field, errorMessage)
```

**不中断执行** — 收集所有校验错误后一次性返回。

## 扩展点

- **存储**: 实现 `RuleSource` 接口可对接数据库、YAML、JSON 等存储格式
- **函数**: 实现 `RuleFunction` 接口注册自定义函数
- **错误分级**: `ValidationError.Severity` 支持 ERROR / WARN 扩展

## 技术栈

- Java 21 (LTS)
- Maven 多模块
- 手写递归下降解析器（零外部依赖）
- JUnit 5
