#!/bin/sh
# Runs the before/after benchmark: every task in bench/tasks, once per repetition, by a coding agent
# without this project ("without") and with it loaded as a Claude Code plugin ("with").
#
# Each run starts from a fresh copy of bench/template and calls `claude -p` with the same model, the
# same prompt, the same tools and the same turn limit. The only difference between the arms is
# --plugin-dir. Runs are sequential. Score them afterwards with:  java bench/Score.java <out dir>
#
# This calls a model and costs money or plan usage. See bench/README.md before running it.
#
#   MODEL=claude-sonnet-5-6 REPS=3 sh bench/run.sh
#
# Settings (environment variables):
#   MODEL      model id passed to claude --model             (default: claude-sonnet-5-6)
#   REPS       repetitions per task and arm                   (default: 3)
#   ARMS       which arms to run                              (default: "without with")
#   TASKS      task file name pattern, e.g. '0[1-3]-*'        (default: all)
#   MAX_TURNS  turn limit per run                             (default: 40)
#   OUT        output directory                               (default: ~/mjg-bench-runs/<UTC timestamp>)
#   CLAUDE     the claude executable                          (default: claude)
set -eu

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
MODEL="${MODEL:-claude-sonnet-5-6}"
REPS="${REPS:-3}"
ARMS="${ARMS:-without with}"
TASKS="${TASKS:-*}"
MAX_TURNS="${MAX_TURNS:-40}"
OUT="${OUT:-$HOME/mjg-bench-runs/$(date -u +%Y%m%dT%H%M%SZ)}"
CLAUDE="${CLAUDE:-claude}"

command -v "$CLAUDE" >/dev/null 2>&1 || { echo "run.sh: '$CLAUDE' not found. Install Claude Code or set CLAUDE." >&2; exit 64; }
command -v git >/dev/null 2>&1 || { echo "run.sh: git is needed" >&2; exit 64; }
mkdir -p "$OUT"

{
    echo "model=$MODEL"
    echo "reps=$REPS"
    echo "arms=$ARMS"
    echo "max_turns=$MAX_TURNS"
    echo "claude_version=$("$CLAUDE" --version 2>/dev/null | head -n 1)"
    echo "project_commit=$(git -C "$ROOT" rev-parse HEAD 2>/dev/null || echo unknown)"
    echo "started=$(date -u +%Y-%m-%dT%H:%M:%SZ)"
} > "$OUT/meta.properties"

# The tools both arms may use. Bash is limited to the build and to running Java, so an agent can
# compile its work (and, with the plugin, run the scanner) but cannot reach anything else.
# Web access is off in both arms, so neither can look the answer up.
run_one() { # run_one <arm> <task file> <rep>
    arm=$1; task=$2; rep=$3
    name=$(basename "$task" .md)
    dir="$OUT/$arm/$name/$rep"
    mkdir -p "$(dirname "$dir")"
    cp -R "$ROOT/bench/template" "$dir"
    ( cd "$dir" && git init -q . && git add -A \
        && git -c user.email=bench@example.com -c user.name=bench commit -qm template )


    echo "$(date -u +%H:%M:%S) $arm $name #$rep"
    # --setting-sources project keeps the user's own settings, and any copy of this plugin installed
    # there, out of both arms. The project has no settings of its own.
    if [ "$arm" = with ]; then set -- --plugin-dir "$ROOT"; else set --; fi
    ( cd "$dir" && "$CLAUDE" -p "$(cat "$task")" \
        --model "$MODEL" \
        --output-format stream-json --verbose \
        --max-turns "$MAX_TURNS" \
        --permission-mode acceptEdits \
        --setting-sources project \
        --strict-mcp-config \
        --no-session-persistence \
        --allowedTools Read Write Edit MultiEdit Glob Grep "Bash(mvn:*)" "Bash(./mvnw:*)" "Bash(java:*)" \
        --disallowedTools WebFetch WebSearch \
        "$@" ) > "$dir.jsonl" 2> "$dir.err" || echo "  claude exited $? (kept; the scorer records it)"

    # Guard: the plugin must be loaded in the "with" arm and absent from the "without" arm.
    # The working directory and the plugin directory can contain the repository's name, so drop the
    # cwd field and look only for the plugin's name as Claude Code lists it.
    init=$(grep -m 1 '"subtype":"init"' "$dir.jsonl" | sed 's/"cwd":"[^"]*"//' || true)
    if [ -z "$init" ]; then
        echo "run.sh: no init event in $dir.jsonl; see $dir.err" >&2; exit 1
    fi
    case "$arm:$init" in
        with:*modern-java-guidance*|without:*) ;;
        *) echo "run.sh: the plugin did not load in the with arm ($dir.jsonl)" >&2; exit 1 ;;
    esac
    case "$arm:$init" in
        without:*modern-java-guidance*) echo "run.sh: the plugin leaked into the without arm ($dir.jsonl)" >&2; exit 1 ;;
    esac
}

for rep in $(seq 1 "$REPS"); do
    for task in "$ROOT"/bench/tasks/$TASKS.md; do
        # Alternate which arm goes first, so neither always runs on a warmer cache or a quieter hour.
        if [ $((rep % 2)) -eq 1 ]; then order="$ARMS"; else order=$(echo "$ARMS" | awk '{for (i = NF; i > 0; i--) printf "%s ", $i}'); fi
        for arm in $order; do run_one "$arm" "$task" "$rep"; done
    done
done

echo "finished=$(date -u +%Y-%m-%dT%H:%M:%SZ)" >> "$OUT/meta.properties"
echo "Done. Score with: cd \"$ROOT\" && java bench/Score.java \"$OUT\""
