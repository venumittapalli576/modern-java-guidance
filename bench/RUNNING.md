# Running the benchmark on your own computer

This runs Claude Code 60 times on your account, so it uses your Claude plan's limits or, with an API key, costs money. The estimate is about $10 to $30 on Claude Sonnet 5.6. Do the pilot first: it runs 2 of the 60 and shows the real cost before you commit to the rest.

## 1. What you need

- **Claude Code**, signed in. Check with `claude --version`, and run `claude` once if you have never signed in. The runs use whatever Claude Code is signed in with: your Claude subscription, or the key in `ANTHROPIC_API_KEY` if you have set one. Nothing in this folder reads or stores a key.
- **git** and **Maven 3.9 or later** (`mvn -v`).
- **A JDK 25 or later** for scoring, because the template project targets Java 25. On macOS with Homebrew: `brew install openjdk`, then `export JAVA_HOME="$(/usr/libexec/java_home -v 25+)"`. `java -version` should say 25 or later.
- macOS or Linux. On Windows, use WSL.
- About 2 GB of disk for the Maven downloads and the 60 project copies.

## 2. Get the harness

Until the pull request is merged, it lives on its branch:

```sh
git clone -b claude/bench-harness https://github.com/venumittapalli576/modern-java-guidance
cd modern-java-guidance
```

## 3. Pilot: one task, one run per arm

```sh
TASKS='01-*' REPS=1 sh bench/run.sh
java bench/Score.java ~/mjg-bench-runs/<the folder it printed>
```

Check three things in the summary it prints:

1. Two runs, `without` and `with`, and neither stopped early.
2. The cost column. Multiply the total by 30 for the full run. If that is more than you want to spend, stop here.
3. `run.sh` did not stop with "the plugin did not load" or "leaked". If it did, send me the two `.jsonl` files next to the run folders and don't go on.

## 4. The full run

```sh
REPS=3 sh bench/run.sh
```

It runs the 60 runs one after another and prints a line as each one starts. I haven't timed it; expect a few minutes a run, so a few hours in all. You can leave it running. If it stops partway, the runs so far are kept and can be scored.

To use another model, put `MODEL=<model id>` in front, for example `MODEL=claude-opus-5-6`. Opus costs about twice as much per token.

## 5. Score it

From the `modern-java-guidance` folder, with `JAVA_HOME` set to the JDK 25:

```sh
java bench/Score.java ~/mjg-bench-runs/<the folder it printed>
```

This builds each of the 60 projects with Maven, so it takes a while too. It writes `summary.md` and `results.csv` into that folder.

## 6. Send the results back

Zip these three files from the run folder and attach the zip in the chat:

- `summary.md`
- `results.csv`
- `meta.properties`

Leave out the `.jsonl` transcripts and the project folders unless I ask for them: they hold the full agent sessions, which include your home folder's path.

## What the runs can do on your computer

Each run works in its own copy of the template under `~/mjg-bench-runs`. Claude Code may read and edit files there, and run `mvn` and `java`, and nothing else: no other shell commands and no web access. Maven runs whatever build the agent writes into that copy's `pom.xml`, as it would for any project you build. None of your own Claude Code settings or plugins are loaded in either arm.
