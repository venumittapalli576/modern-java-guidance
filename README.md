# modern-java-guidance

**Get your coding agent off 2014 Java.**

[![CI](https://github.com/venumittapalli576/modern-java-guidance/actions/workflows/ci.yml/badge.svg)](https://github.com/venumittapalli576/modern-java-guidance/actions/workflows/ci.yml)
[![License: Apache 2.0](https://img.shields.io/badge/license-Apache%202.0-blue.svg)](LICENSE)
[![Guides: 118](https://img.shields.io/badge/guides-118-success.svg)](skills/modern-java-guidance/INDEX.md)
[![Runs on: JDK 17+](https://img.shields.io/badge/runs%20on-JDK%2017%2B-orange.svg)](#the-scanner)

Most Java ever published was written for Java 8 and Spring Boot 1 or 2, and that is what a coding agent has read the most of. Ask one for a Spring Boot service and you get `javax.persistence`, `WebSecurityConfigurerAdapter`, `RestTemplate`, `@MockBean`, JUnit 4 and a Dockerfile with `-XX:MaxPermSize`. On Spring Boot 4 and Java 25, half of that does not compile and some of it stops the JVM from starting.

AI application code has it worse, because that ecosystem moves fastest. Ask for a Spring AI service and you get `spring-ai-openai-spring-boot-starter`, `FunctionCallback` and `.model("gpt-4")`. The starter was renamed before Spring AI 1.0 shipped, `FunctionCallback` is gone from Spring AI 2, and OpenAI shut `gpt-4` down on 23 October 2026. It compiles in the agent's head and nowhere else.

This repository is three things that fix it:

- **118 guides**, each one legacy pattern with its current replacement, the version where the replacement arrived, and the version where the old form was deprecated or removed.
- **A scanner** that enforces the same guides. It is one Java file with no dependencies. If you have a JDK, you can run it.
- **An agent skill and a Claude Code hook**, so the agent writes the current form and gets corrected on the lines it just wrote.

![The scanner reporting removed APIs in a Spring Security configuration written the way agents write it](docs/demo.svg)

The picture is the scanner's real output on [`examples/legacy-shop`](examples/legacy-shop), drawn by [`docs/demo/make-demo.sh`](docs/demo/make-demo.sh) so that it cannot drift from what the scanner prints.

## Try it in a minute

You need a JDK 17 or later; `java -version` tells you which one is on your `PATH`. Nothing is installed and nothing leaves your machine.

```sh
git clone --depth 1 https://github.com/venumittapalli576/modern-java-guidance
java modern-java-guidance/skills/modern-java-guidance/scripts/LegacyScan.java scan /path/to/your/project
```

The scanner reads the Java level and Spring Boot version from your `pom.xml` or `build.gradle` and reports only what applies to them. On a Spring Boot 2.7 project it will not tell you to use `jakarta.*`. To see what an upgrade would break, ask:

```sh
java .../LegacyScan.java scan . --boot 4.0 --java 25 --min deprecated
```

If the first thing you see is a page of compiler errors such as `error: ';' expected` at a line with `record`, the `java` on your `PATH` is older than 17. Run the same command with a newer JDK, for example `$JAVA_HOME/bin/java` or the full path to one.

## Install it for your agent

**Claude Code**, with the hook that checks every edit:

```
/plugin marketplace add venumittapalli576/modern-java-guidance
/plugin install modern-java-guidance@modern-java-guidance
```

**Codex, Cursor, Copilot, Gemini CLI and other agents that load skills:**

```sh
npx skills add venumittapalli576/modern-java-guidance
```

**By hand:** copy `skills/modern-java-guidance/` into your agent's skills directory, for example `.claude/skills/` or `.agents/skills/`. The folder is self-contained: the guides, the index and the scanner travel together.

## What the agent sees

With the Claude Code plugin installed, the agent writes a file and the hook answers. The first run compiles the scanner, which takes about two seconds. After that it answers in about 0.2 seconds. This is the real message for the security configuration in [`examples/legacy-shop`](examples/legacy-shop), with the explanations shortened here:

```
modern-java-guidance: 6 legacy patterns in what you just wrote to SecurityConfig.java (project: Java 21, Spring Boot 4.1).
- line 9 (and 1 more) [removed] Declare a SecurityFilterChain bean instead of extending WebSecurityConfigurerAdapter. ...
- line 16 [deprecated] Use @EnableMethodSecurity instead of @EnableGlobalMethodSecurity. ...
- line 19 [superseded] Inject dependencies through the constructor, not @Autowired fields. ...
- lines 24, 25, 26 [removed] Configure HttpSecurity with the lambda DSL, without and(). The chained style,
  csrf().disable() joined with and(), was deprecated in Spring Security 6.1 and removed in 7.0 (Spring Boot 4).
  Each configurer takes a lambda, available since 5.2. (guide: security-lambda-dsl)
- line 27 [removed] Use authorizeHttpRequests instead of authorizeRequests. ...
- line 28 [removed] Use requestMatchers instead of antMatchers, mvcMatchers and regexMatchers. ...
Fix these before moving on. Each guide has a full before and after:
  .../guides/spring-security/security-filter-chain.md
  .../guides/spring-security/security-lambda-dsl.md
  ...
If a pattern is deliberate, keep it and add a comment on that line: // modern-java:ignore <id> <reason>
```

Three properties matter here:

- **It only looks at the lines the agent just wrote.** Editing one method in a legacy class does not produce a wall of complaints about the rest of the file, and does not tempt the agent into rewriting code nobody asked it to touch.
- **It knows the project's versions.** The same `@MockBean` is fine on Boot 3.3, deprecated on 3.4 and removed on 4.0, and the hook says which.
- **It cannot break your session.** No JDK, a JDK older than 17, bad input or an internal error all end in a silent exit.

## AI application code

Seventeen of the guides are about building LLM applications on the JVM: Spring AI 1 and 2, LangChain4j 1.x, the provider SDKs, and model ids. [`examples/legacy-assistant`](examples/legacy-assistant) is a support assistant the way a 2024 tutorial writes it. This is the scan, with all but one explanation left out:

```
$ java LegacyScan.java scan examples/legacy-assistant

pom.xml
     27  removed     Use the Spring AI 1.0 starter names  [spring-ai-starter-names]
     31  removed     Use the chat memory repository modules and keys  [spring-ai-chat-memory-repository]
     34  deprecated  Use the official OpenAI Java SDK, not the archived community client  [openai-official-java-sdk]

src/main/java/com/example/assistant/SupportAssistant.java
      3  removed     Use ChatMemory.CONVERSATION_ID for the conversation id  [spring-ai-conversation-id]
      6  removed     Use MessageChatMemoryAdvisor and pass the conversation id per call
      8  removed     Use @Tool and ToolCallback instead of FunctionCallback  [spring-ai-tool-callbacks]
     19  removed     Do not hard-code a retired model id  [retired-model-ids]
                     OpenAI shut down gpt-4, gpt-4-turbo and gpt-3.5-turbo on 2026-10-23. Claude 3.x, Claude 4.0 and
                     4.1, and Gemini 1.x and 2.0 ids are retired as well. A request that names a retired id fails.
     20  removed     Use MessageChatMemoryAdvisor and pass the conversation id per call
     21  removed     Use @Tool and ToolCallback instead of FunctionCallback  [spring-ai-tool-callbacks]
     32  removed     Use ChatMemory.CONVERSATION_ID for the conversation id  [spring-ai-conversation-id]

src/main/resources/application.properties
      2  removed     Do not hard-code a retired model id  [retired-model-ids]
      2  deprecated  Drop .options from Spring AI configuration keys  [spring-ai-options-properties]
      3  deprecated  Drop .options from Spring AI configuration keys  [spring-ai-options-properties]
      4  removed     Select a model provider with spring.ai.model.*  [spring-ai-model-selection]
      5  removed     Use the chat memory repository modules and keys  [spring-ai-chat-memory-repository]

Project: Java 25, Spring Boot 4.1 [pom.xml]
15 findings in 3 of 3 files: 12 removed, 3 deprecated
```

[`examples/modern-assistant`](examples/modern-assistant) is the same assistant on Spring AI 2: `@Tool` methods, `MessageChatMemoryAdvisor`, a conversation id on every call, and the model id in configuration. CI builds it.

The retired-model check is deliberately narrow. It knows ids that the provider's own page lists as shut down, it reads Java strings and Spring configuration files, and it leaves alone anything with a platform prefix (`anthropic.claude-...` on Bedrock, `openai/gpt-...` behind a gateway) and any line that names a deployment, because those follow someone else's schedule.

## What it covers

118 guides in 19 categories. The full list, with statuses and version ranges, is in [INDEX.md](skills/modern-java-guidance/INDEX.md).

| Area | Examples |
|---|---|
| Jakarta EE | `javax.persistence`, `javax.servlet`, `javax.validation` to `jakarta.*`, without touching the `javax` packages that belong to the JDK |
| Spring Security 6 and 7 | `WebSecurityConfigurerAdapter`, `authorizeRequests`, `antMatchers`, the `and()` DSL, `@EnableGlobalMethodSecurity`, the old OAuth2 annotations |
| Spring Boot 3 and 4 | Renamed starters, moved test slice packages, `@MockBean`, removed Undertow, renamed configuration keys that are silently ignored, `spring.factories`, `org.springframework.lang` nullness annotations to JSpecify |
| Spring Web | `RestTemplate` to `RestClient`, `WebClient.block()`, Feign to HTTP service clients, Springfox to springdoc, problem details |
| Data | Hibernate 6 and 7 removals (`@Type(type=...)`, `@Where`, versioned dialects, legacy Criteria), `getOne`, Lombok `@Data` on entities |
| Jackson 3 | `com.fasterxml.jackson.databind` to `tools.jackson`, and the annotations that did not move |
| Testing | JUnit 4 to Jupiter, `@MockitoBean`, `RestTestClient`, `@ServiceConnection` |
| Java language | Records, pattern matching, switch expressions, text blocks, sequenced collections, `Stream.toList()` |
| JDK APIs | `java.time`, the HTTP client, `DatatypeConverter`, Nashorn, `new URL`, `new Locale`, wrapper constructors, the Security Manager |
| Concurrency | Virtual threads, scoped values, and what is still a preview |
| Runtime | 36 JVM flags that stop a current JVM from starting, deprecated container base images |
| Build | `maven.compiler.release`, removed Gradle configurations, relocated artifacts, Java 8 under a Boot 3 parent |
| Spring AI 1 and 2 | Milestone starter names, `FunctionCallback`, `PromptChatMemoryAdvisor`, `toolNames`, `AnthropicApi`, the Azure OpenAI module, MCP annotation packages, renamed configuration keys |
| LangChain4j 1.x | `ChatLanguageModel`, `generate`, `StreamingResponseHandler<AiMessage>`, `Tokenizer` |
| LLM providers | Model ids that have been shut down, the archived community OpenAI client, the deprecated Vertex AI `generativeai` package |
| Ecosystem | Zuul, Hystrix and Ribbon, Sleuth, `@StreamListener`, Kafka `ListenableFuture`, Spring Batch builder factories, JJWT 0.9, AWS SDK 1.x, Log4j 1 |

Every finding has one of four statuses:

| Status | Meaning |
|---|---|
| removed | Gone on this project's versions. It does not compile, does not start, or is silently ignored |
| deprecated | Still works, officially deprecated, usually scheduled for removal |
| hazard | Compiles and runs, but is a known source of bugs or is not what it appears to be |
| superseded | Works and is not deprecated, but there is a clearly better standard replacement |

## Things that look modern but are not

A lot of "modern Java" advice written for agents is itself out of date. These guides exist because generated code that otherwise looks current keeps getting them wrong:

- **The model id in the example is retired.** `gpt-4`, `gpt-3.5-turbo`, `claude-3-5-sonnet-20241022` and `gemini-1.5-pro` are the ids most sample code uses, and none of them answers any more. An agent should never write a model id from memory.
- **`StructuredTaskScope` is still a preview**, in its seventh round in Java 27. Its API changed in Java 25, so the `ShutdownOnFailure` example from every Java 21 article no longer compiles.
- **String templates (`STR."..."`) were withdrawn** in Java 23. They are in no release.
- **"Replace `synchronized` with `ReentrantLock` to avoid pinning virtual threads"** was right for Java 21 to 23. Java 24 removed the problem (JEP 491), and the rewrite now only adds risk. The scanner even catches the comment that usually accompanies it.
- **Jackson's annotations did not move** to `tools.jackson`. Only databind, core and the modules did.
- **Spring Boot 4 still runs on Java 17.** An upgrade is not a reason to raise the Java level.

## The scanner

```
java LegacyScan.java scan [paths]            Scan files or directories
java LegacyScan.java scan --changed [ref]    Only lines changed since a git ref, plus new files
java LegacyScan.java scan --min deprecated   Hide the superseded tier
java LegacyScan.java scan --format github    Annotations for a pull request
java LegacyScan.java scan --format sarif     SARIF 2.1.0 for GitHub code scanning
java LegacyScan.java explain <id>            Print one guide
java LegacyScan.java search <words>          Find a guide by keyword
java LegacyScan.java list [category]         List every guide
java LegacyScan.java selftest                Prove every guide against its own examples
```

It scans `.java` files, `pom.xml`, Gradle builds, `application.properties` and `application.yml` (nested YAML keys are matched by their dotted path), Dockerfiles, Compose files and shell scripts. Comments and string literals are handled separately, so a mention of `RestTemplate` in a comment is not a finding.

**Carbon date.** Each guide records the year its replacement became available. The scanner ends its report with the oldest one it found:

```
42 findings in 8 of 9 files: 20 removed, 11 deprecated, 1 hazard, 10 superseded
Carbon date: 2014. The oldest pattern here (base64-and-hex) has had a standard replacement for 12 years.
```

**As a GitHub Action.** One step runs the scanner from this repository's `action.yml`. It needs a JDK 17 or later, and uses the one on `PATH` or a JDK the GitHub-hosted runner image already has, so `actions/setup-java` is only needed on a runner without one. Findings show as annotations on the pull request, and the step fails when one is at or above `fail-on`:

```yaml
- uses: actions/checkout@v4
- uses: venumittapalli576/modern-java-guidance@main   # or pin a commit SHA; there is no release tag yet
  with:
    path: .                 # files or directories, separated by spaces
    fail-on: deprecated     # removed (default), deprecated, hazard, superseded or never
```

To report only what a pull request adds, check out with `fetch-depth: 0` and add `changed: origin/${{ github.base_ref }}`. To send the findings to code scanning as well, give the job `security-events: write` and add `upload-sarif: true`; the action then runs a second pass in SARIF and uploads it with `github/codeql-action/upload-sarif`. The other inputs match the scanner's options: `format` (github, text, json or sarif), `min`, `java`, `boot`, `only`, `disable`, `sarif-file` and `category`. The outputs are `exit-code` and `sarif-file`. This repository's CI runs the action on Linux, Windows and macOS against the example projects; the code scanning upload is not tested there, because it would create alerts in this repository.

**In CI without the action.** The exit code is 1 when a `removed` finding exists, which you can change with `--fail-on`. To hold pull requests to "no new legacy code" without touching what is already there:

```yaml
- uses: actions/checkout@v4
  with:
    fetch-depth: 0
- run: |
    git clone --depth 1 https://github.com/venumittapalli576/modern-java-guidance "$RUNNER_TEMP/mjg"
    java "$RUNNER_TEMP/mjg/skills/modern-java-guidance/scripts/LegacyScan.java" \
      scan . --changed "origin/${{ github.base_ref }}" --format github --fail-on deprecated
```

**In GitHub code scanning.** With `--format sarif`, findings become code scanning alerts in the repository's Security tab and on pull requests. File paths in the SARIF file are relative to the root of the git repository being scanned, as code scanning expects:

```yaml
permissions:
  contents: read
  security-events: write   # to upload the results
steps:
  - uses: actions/checkout@v4
  - uses: actions/setup-java@v4
    with:
      distribution: temurin
      java-version: '21'
  - run: |
      git clone --depth 1 https://github.com/venumittapalli576/modern-java-guidance "$RUNNER_TEMP/mjg"
      java "$RUNNER_TEMP/mjg/skills/modern-java-guidance/scripts/LegacyScan.java" \
        scan . --format sarif --fail-on never > legacy-scan.sarif
  - uses: github/codeql-action/upload-sarif@v4
    with:
      sarif_file: legacy-scan.sarif
      category: legacy-scan
```

`removed` findings are errors, `deprecated` and `hazard` are warnings, and `superseded` are notes. `--fail-on never` lets the upload run whatever the scan finds. On a private repository, code scanning needs GitHub Code Security to be enabled ([GitHub's guide](https://docs.github.com/en/code-security/how-tos/find-and-fix-code-vulnerabilities/integrate-with-existing-tools/upload-sarif-file)).

**Suppressing a finding.** Put a comment on the line or the line above it. Say why.

```java
Date issued = new Date(); // modern-java:ignore java-time the billing SDK takes a java.util.Date
```

**When the build hides its versions.** If the Java level or Boot version comes from a parent POM the scanner cannot see, it says what it assumed. Pin them with a `.modern-java` file at the project root:

```
java=21
boot=3.5
disable=switch-expressions
```

## How it stays honest

Guidance for agents is easy to write and easy to get wrong, so this project checks itself.

- **The guides are the rules.** Each guide's front matter carries its own detection patterns. There is no second rule file to drift away from the documentation.
- **Every guide proves itself.** `selftest` checks that each guide's Before example is caught, that every detector is exercised by an example, and that every After example is clean under all 118 guides. It currently covers 154 detectors and 274 examples.
- **The After code builds.** [`examples/modern-jdk`](examples/modern-jdk) compiles with `-Xlint:deprecation,removal -Werror`, [`examples/modern-shop`](examples/modern-shop) is a Spring Boot 4 application that CI builds and tests on JDK 25, and [`examples/modern-assistant`](examples/modern-assistant) is built the same way against Spring AI 2.0.1.
- **The JVM flag guides were run, not remembered.** All 36 options listed as stopping the JVM were passed to JDK 21 and observed to end in `Could not create the Java Virtual Machine`.
- **Every guide cites a primary source**: a JEP, the Spring or Hibernate migration guide, or the project's own release notes.
- **Model retirements were read from each provider's own deprecations page** on 6 December 2026. The guide lists every id with its shutdown date.
- **It was tried on real code** on 11 November 2026:

| Project | Files scanned | Result |
|---|---|---|
| [spring-petclinic](https://github.com/spring-projects/spring-petclinic) at `500158f` (Boot 4.1) | 79 | 6 findings, all superseded. `RestTemplate` in tests and one `collect(Collectors.toList())` |
| [jhipster-sample-app](https://github.com/jhipster/jhipster-sample-app) at `6b000b5` (Boot 4.1) | 167 | 6 findings: 2 deprecated starter names, 4 superseded |
| [apache/kafka](https://github.com/apache/kafka) at `0e67542` (not a Spring project) | 6,463 | No Spring findings. 1 deprecated import in a test fixture, 1,278 superseded. 29 seconds on two cores |

The first version of several detectors was wrong on Kafka: it flagged Kafka's own `Timer` class, `new Thread(...)` in shutdown hooks, and Jackson 2 imports in a project that has nothing to do with Spring Boot. Those were fixed before release. That is the reason the table is here.

A second trial on 27 December 2026 scanned ten more projects, from applications to Guava, Dubbo and Spring AI itself, and read a sample of every rule's findings. It found nine causes of wrong findings and fixed seven of them; the two still open are listed with the counts in [docs/real-code-trial.md](docs/real-code-trial.md).

## Limits

- **Whether it makes agents write better code has not been measured yet.** The checks above show that the guides and the scanner are right about Java; they do not show the effect on an agent. [`bench/`](bench) is a harness for a before/after comparison with and without this project, and its results, including a null or negative one, will be published there.
- **It matches patterns. It does not compile your code.** There is no type resolution, so a class of yours named `RestTemplate` would be flagged. Treat a finding as a strong hint and read the line. Detectors are deliberately narrow, and when in doubt they stay quiet.
- **For bulk migration, use [OpenRewrite](https://docs.openrewrite.org/).** It rewrites a whole codebase with full type information. This project does a different job: it keeps new code from being written the old way, and tells you where you stand.
- **Version detection reads the build file as text.** Maven parents, the Spring Boot Gradle plugin, toolchains and version catalogs are understood. Versions computed in build logic are not, and then you need `.modern-java`.
- **Tested on Linux with JDK 21.** CI adds JDK 17 and 25, an `npx skills add` install, and a Windows job that runs the tests and the hook in Git Bash on a CRLF checkout and the scanner from PowerShell. The hook is a POSIX shell script, so on Windows it needs the Git Bash that Claude Code already uses. Nobody has used the Claude Code plugin on a real Windows machine yet.
- **It will go stale too.** Spring Boot 4.2 and Spring Framework 7.1 are arriving as this is published, and model ids are retired every few months. Guides carry versions and sources so that they can be corrected.

## Contributing

A guide is one Markdown file with a Before and an After. If you have watched an agent write something that stopped being right years ago, that is a guide. See [CONTRIBUTING.md](CONTRIBUTING.md). Corrections are as welcome as additions: if a version number or a claim here is wrong, open an issue with the source.

## Credits

This project is built with AI coding agents (Claude Code), directed and reviewed by the maintainer, and the commit history shows it. That is also why it checks itself: the self-test, the compiled examples, the real-codebase trials and a primary source for every guide are there so that nothing here has to be taken on trust.

The idea of version-aware guidance plus a legacy scan comes from [GoogleChrome/modern-web-guidance](https://github.com/GoogleChrome/modern-web-guidance), which does this for the web platform. This is the same idea for Java and Spring. It is an independent project and is not affiliated with Google, Oracle, Broadcom or the Spring team.

## License

[Apache License 2.0](LICENSE)
