# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Build & Test Commands

```bash
mvn test                          # Run all tests
mvn test -pl ruleweaver-core      # Test single module
mvn test -Dtest=RuleEngineTest    # Run single test class
mvn test -Dtest="RuleEngineTest#fullPipeline"  # Run single test method
mvn compile                       # Compile all modules
mvn package -DskipTests           # Package without tests
```

### Benchmarks

```bash
mvn -pl ruleweaver-benchmark -am package -DskipTests  # Build benchmark JAR
./run-benchmark.sh                                     # Run all benchmarks
./run-benchmark.sh Compilation                         # Run compilation benchmarks only
```

## Architecture

RuleWeaver is a pre-compiling business rule engine. Rules defined in CSV are parsed into an AST, then compiled once into Java lambdas for zero-overhead runtime execution.

**Data flow:**
```
CSV → CsvRuleSource → ExpressionParser → AST (RuleNode) → RuleCompiler → CompiledRule (Lambda)
                                                                           ↓
                                                              RuleEngine.execute(context)
                                                                           ↓
                                                                    RuleResult(data, errors)
```

**Two-phase execution (critical invariant):** SET rules run first (enrichment), then ASSERT rules (validation). This ensures ASSERT validates already-populated defaults.

### Module Dependencies

```
ruleweaver-core (zero external runtime deps)
    ↑
ruleweaver-loader (depends on core)
    ↑
ruleweaver-test (depends on core + loader)
ruleweaver-benchmark (depends on core)
```

### Core Package Map

| Package | Responsibility |
|---------|---------------|
| `model` | Sealed AST nodes — `ExpressionNode` permits `LiteralNode`, `PathNode`, `BinaryOpNode`, `UnaryOpNode`, `FunctionCallNode`, `CaseNode` |
| `parser` | Hand-written recursive descent parser, zero dependencies |
| `compiler` | `RuleCompiler` transforms AST → `Predicate<RuleContext>` (conditions) and `Function<RuleContext, Object>` (expressions) |
| `engine` | `RuleEngine` — splits rules by type, sorts by priority, iterates compiled rules |
| `path` | `CompiledPath` — pre-tokenized dot paths (FIELD/WILDCARD/INDEX) for fast nested map navigation |
| `function` | `FunctionRegistry` with case-insensitive lookup; built-ins: PARAM, NOW, UUID |
| `context` | `RuleContext` (data + params + errors), `RuleResult`, `ValidationError` |

### Extension Points

- **Custom functions:** `FunctionRegistry.register(name, RuleFunction)` before compilation
- **Custom storage:** Implement `RuleSource` interface (CsvRuleSource provided as reference)
- **Custom scope:** `ScopeNode(path, forEach=true)` for array iteration with child contexts

## Code Conventions

- Java 21 records and sealed interfaces throughout the AST model
- `@DisplayName` and `@Nested` in JUnit 5 tests
- Test method naming: `shouldXxxWhenYyy` pattern
- Javadoc on all public APIs
- No external runtime dependencies in core module
- Chinese comments and documentation (产品经理-facing docs are in Chinese)
