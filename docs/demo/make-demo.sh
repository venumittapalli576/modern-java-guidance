#!/bin/sh
# Regenerates docs/demo.svg from the scanner's real output on examples/legacy-shop.
# Run it after a change to the guides it shows: sh docs/demo/make-demo.sh
set -eu
ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
unset JAVA_TOOL_OPTIONS
cd "$ROOT/examples/legacy-shop"
NO_COLOR=1 java "$ROOT/skills/modern-java-guidance/scripts/LegacyScan.java" \
    scan src/main/java/com/example/shop/SecurityConfig.java --min deprecated 2>/dev/null \
  | java "$ROOT/docs/demo/RenderDemo.java" \
    "examples/legacy-shop" \
    "java LegacyScan.java scan src/main/java/com/example/shop/SecurityConfig.java --min deprecated" \
    "LegacyScan output for a Spring Security configuration of the kind agents write, on a Spring Boot 4.1 project: 7 findings, 6 of them APIs that were removed" \
  > "$ROOT/docs/demo.svg"
echo "Wrote $ROOT/docs/demo.svg"
