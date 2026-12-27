# Benchmark: does an agent write more current Java with these guides?

**Status: the harness is ready and tested with a stand-in for the model. It has not been run against a real model yet, so there are no results.** This page says what it will measure, how, what it costs, and what it cannot show. Results will go in `bench/results/` with the exact model, date and commit.

The harness was written by an AI coding agent (Claude Code) and reviewed by the maintainer.

## The question

Given the same request, the same model and the same starting project, does a coding agent with this project installed write code that builds and uses current APIs more often than the same agent without it?

## Method

- **Starting point.** [`template/`](template) is a small Spring Boot 4.1 service on Java 25 with no legacy patterns: the scanner reports nothing on it and it builds. Every run starts from a fresh copy.
- **Tasks.** Ten requests in [`tasks/`](tasks), written the way a developer would ask, without naming versions or APIs: Spring Security, an HTTP client, JPA, a controller test with mocks, a Dockerfile, a Spring AI chat with a tool and memory, LangChain4j streaming, date handling, JWT with jjwt, and concurrent blocking HTTP calls. They were chosen because each one has a well-known legacy answer that agents tend to write. That makes this a test of the cases the project is built for, not of Java in general.
- **Two arms.** `without`: Claude Code with no plugins and none of the user's own settings. `with`: the same, plus this repository loaded with `--plugin-dir`, which adds the skill and the hook. Same model, prompt, tools (read, write, edit, `mvn`, `java`; no web access) and turn limit. [`run.sh`](run.sh) checks in each run's transcript that the plugin was loaded in `with` and absent from `without`, and stops if not.
- **Repetitions.** Three per task and arm by default, 60 runs in all. The order of the arms alternates between repetitions.
- **Measures**, by [`Score.java`](Score.java):
  1. **Builds:** `mvn test-compile` passes against the real dependencies. Independent of this project.
  2. **javac deprecation warnings** in the runs that build. Independent of this project.
  3. **Scanner findings** (removed, deprecated, hazard; superseded shown apart). Not independent: the `with` arm's hook runs this same scanner while the agent works, so this measure favors it by construction. It is reported because it is the only one that sees build files, Dockerfiles, configuration keys and model ids, and it is never reported without the other two.
  4. **Cost and turns** per run, from the transcript, to show what the plugin adds.

The headline will be the two independent measures. A difference in the scanner measure alone will be reported as that, not as better code.

## What it cannot show

- **One model, one agent.** Results hold for the model and Claude Code version recorded in `meta.properties`. Other agents load skills differently, and other models know different things.
- **Ten tasks picked for this project.** They are the cases where legacy patterns are likely. A general coding benchmark would show a smaller effect, or none.
- **Compiles is not correct.** Nothing runs the application or checks that it does what was asked. Agents may write tests, and `test-compile` compiles them, but their results are not counted.
- **Three repetitions per task** catch large effects only. The summary gives a sign test across tasks for the build rate; with ten tasks, only a consistent difference will be significant.
- **No web access** in either arm. With it, an agent could look the current API up, which would likely narrow the gap.

## Running it

It calls a model, so it costs money or plan usage. [RUNNING.md](RUNNING.md) has the step-by-step guide: what you need, a two-run pilot that shows the real cost, the full run, scoring, and which files to share. In short:

```sh
TASKS='01-*' REPS=1 sh bench/run.sh              # pilot: one task, one run per arm
REPS=3 sh bench/run.sh                           # the full 60 runs
java bench/Score.java ~/mjg-bench-runs/<folder>  # needs a JDK 25 or later; run from the repository folder
```

`Score.java` writes `results.csv` (one row per run) and `summary.md` next to the runs, which go to `~/mjg-bench-runs/` unless `OUT` says otherwise.

### What it costs

An estimate, not a measurement: the pilot measures it, and the summary reports each run's cost from Claude Code's own accounting. A run of 10 to 20 turns reads about 0.5 million input tokens, almost all from the prompt cache, and writes about 10,000 output tokens. At the Claude API prices for Claude Sonnet 5.6 as of December 2026 ($2 per million input tokens, $0.10 for cache reads, $10 per million output tokens), that is roughly $0.15 to $0.50 a run, or about $10 to $30 for the full 60 runs. Claude Opus 5.6 costs twice as much per token. On a Claude subscription the runs use the plan's limits instead.
