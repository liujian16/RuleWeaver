# RuleWeaver Design Document

## Overview

RuleWeaver is a business rule engine for ERP data governance. It provides a DSL that product managers can author in Excel (CSV format) to define default value enrichment and validation rules for complex nested business objects before they are written to the database.

## Tech Stack

- **Language**: Java 21 (LTS)
- **Build**: Maven, multi-module
- **Parser**: Hand-written recursive-descent parser (no ANTLR dependency)
- **Testing**: JUnit 5, TDD workflow

## Architecture

### Modules

```
ruleweaver/
├── pom.xml                          # Parent POM
├── ruleweaver-core/                 # Core engine
│   └── src/main/java/com/ruleweaver/core/
│       ├── model/                   # AST nodes
│       ├── parser/                  # DSL text → AST
│       ├── compiler/                # AST → CompiledRule (lambdas)
│       ├── engine/                  # Pipeline execution
│       ├── path/                    # CompiledPath for nested object resolution
│       ├── function/                # Built-in + SPI for custom functions
│       └── context/                 # RuleContext (data + params + errors)
├── ruleweaver-loader/               # Rule loading
│   └── src/main/java/com/ruleweaver/loader/
│       ├── RuleSource.java          # Storage-agnostic interface
│       └── CsvRuleSource.java       # CSV file loader
└── ruleweaver-test/                 # Integration tests + examples
    └── src/test/resources/rules/
        └── material-rules.csv
```

### Rule Format

CSV files with these columns:

| Column | Required | Notes |
|--------|----------|-------|
| RuleCode | Yes | Unique identifier |
| RuleName | Yes | Display name |
| RuleType | Yes | `SET` or `ASSERT` |
| Scope | No | Object path or `FOR EACH path` |
| Condition | No | Expression |
| Target | SET: Yes | Field path to set |
| Expression | SET: Yes | Value expression |
| ErrorMessage | ASSERT: Yes | Error text, supports `${path}` |
| Priority | No | Execution order (lower = first) |
| Enabled | Yes | `true` / `false` |

### Expression Syntax

- **Paths**: `status`, `material.type` (relative to scope or absolute)
- **Literals**: `"NEW"`, `13`, `true`, `null`
- **Comparison**: `=`, `!=`, `>`, `<`, `>=`, `<=`
- **Logic**: `AND`, `OR`, `NOT`
- **Special**: `IS EMPTY`, `IS NOT EMPTY`
- **CASE**: `CASE WHEN ... THEN ... ELSE ... END`
- **Functions**: `PARAM("key")`, `NOW()`, `LOOKUP("table", key)`
- **Parentheses**: `(` ... `)` for grouping

### AST Model

```
RuleNode (one per CSV row)
├── code, name, type (SET|ASSERT), priority, enabled
├── scope: ScopeNode (path + forEach flag)
├── condition: ExpressionNode
├── target: PathNode
├── expression: ExpressionNode (for SET)
└── errorMessage: String

ExpressionNode (sealed interface)
├── LiteralNode (string, number, boolean, null)
├── PathNode ("material.type")
├── BinaryOpNode (left op right)
├── UnaryOpNode (NOT, IS EMPTY, IS NOT EMPTY)
├── FunctionCallNode (name + args)
└── CaseNode (list of WHEN+THEN + optional ELSE)
```

### Compiled Model

```
CompiledRule
├── type: SET | ASSERT
├── scope: CompiledScope (pre-split path tokens)
├── condition: Predicate<RuleContext>        // compiled lambda
├── target: CompiledPath                     // pre-compiled path tokens
├── expression: Function<RuleContext, Object> // compiled lambda (SET only)
├── errorMessage: String
└── priority: int
```

### Execution Pipeline

1. **Phase 1 — SET rules** (sorted by priority ascending):
   - Resolve scope context
   - Evaluate condition predicate
   - If true: resolve target path, compute expression, set value

2. **Phase 2 — ASSERT rules** (sorted by priority ascending):
   - Resolve scope context (iterate if `FOR EACH`)
   - Evaluate condition predicate
   - If false: collect error (code + field + message)

### Function Extension SPI

```java
@FunctionalInterface
public interface RuleFunction {
    Object apply(List<Object> args, RuleContext context);
}
```

Built-in functions: `PARAM`, `NOW`, `UUID`, `LOOKUP`
Custom functions: implement `RuleFunction`, register via API or `ServiceLoader`.

### API Surface

```java
// Load
RuleSource source = new CsvRuleSource(Path.of("rules/material-rules.csv"));
List<RuleNode> rules = source.load();

// Compile once
RuleEngine engine = RuleEngine.compile(rules);

// Execute per request
RuleContext ctx = RuleContext.of(materialData).withParam("orgId", "ORG001");
RuleResult result = engine.execute(ctx);
// result.data() → enriched object
// result.errors() → List<ValidationError>
```

### Error Handling

- **Parse/compile time**: Fail-fast with clear messages (rule code + position)
- **Runtime**: Collect all ASSERT errors, don't stop at first failure
- **Severity**: ERROR (blocking) / WARN (informational) — extensible

### Development Approach

- TDD: write tests first, then implementation
- Tests run via subagent mode
- Integration tests use realistic material-like test data

### Storage Flexibility

`RuleSource` interface decouples the engine from storage format. CSV ships first; YAML, JSON, database adapters can be added without touching the core engine.
