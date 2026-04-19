#!/bin/bash
# Run RuleWeaver JMH benchmarks.
# Usage:
#   ./run-benchmark.sh                  # Run all benchmarks
#   ./run-benchmark.sh Compilation     # Run only compilation benchmarks
#   ./run-benchmark.sh Execution       # Run only execution benchmarks
#   ./run-benchmark.sh -jvmArgsAppend "-Dsome=flag"  # Pass extra JVM args

set -e
cd "$(dirname "$0")"

# Build the shaded JAR if needed
if [ ! -f "ruleweaver-benchmark/target/ruleweaver-benchmarks.jar" ]; then
    echo "Building benchmark JAR..."
    mvn -pl ruleweaver-benchmark -am package -DskipTests -q
fi

PATTERN="${1:-.*}"

echo "========================================"
echo " RuleWeaver JMH Performance Benchmark"
echo " Pattern: $PATTERN"
echo "========================================"

java -jar ruleweaver-benchmark/target/ruleweaver-benchmarks.jar \
    "$PATTERN" \
    -wi 3 -i 5 \
    -bm avgt \
    -tu ms \
    -prof gc \
    -jvmArgs "-Xms512m -Xmx512m"
