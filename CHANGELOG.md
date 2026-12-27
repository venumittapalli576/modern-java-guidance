# Changelog

## Unreleased

- New guide `jspecify-null-safety` (Spring Boot 4+, deprecated): flags imports and fully qualified uses of `@Nullable`, `@NonNull`, `@NonNullApi` and `@NonNullFields` from `org.springframework.lang`, which Spring Framework 7 deprecates in favor of JSpecify. The guide shows `@NullMarked` in `package-info.java` and the annotation placement that changes for arrays, varargs and qualified types. 118 guides.
- `--format sarif`: SARIF 2.1.0 output for GitHub code scanning and other SARIF viewers. One rule per guide that has a finding, with its note, its source and a link to the guide; `removed` is an error, `deprecated` and `hazard` warnings, `superseded` notes, the same as `--format github`. File paths are relative to the root of the git repository that holds the first scanned path (the working directory outside git), symbolic links are resolved, and the log does not record the local directory. Guide links appear only for guides from this project, not for a `--guides` directory of your own. The README shows a workflow that uploads the result with `github/codeql-action/upload-sarif`.

Scanner fixes:

- `--changed` with a ref git does not know is now an error (exit 64). It used to compare against the index instead and could pass CI with nothing checked.
- `--changed` no longer depends on the user's git configuration: file names with non-ASCII characters are found, and `diff.mnemonicPrefix` or `diff.noprefix` no longer hide every change. In a repository with no commits yet, staged files count as new.
- A directory given through a symbolic link is scanned. It used to look empty, and `--changed` matched nothing through a link (macOS puts temporary directories behind one).
- A file that is not valid UTF-8 is scanned, with the invalid bytes replaced, instead of being skipped without a word.
- A jenv `.java-version` such as `openjdk64-17.0.2` is read as Java 17, not 64.
- Comments in Gradle builds are ignored, so a commented-out `jvmToolchain(8)` no longer wins over the real setting.
- `--format github` escapes `,` and `:` in file names, which used to cut the annotation short.
- `--version` reports 0.2.0, the released version, instead of 0.1.0.

False positives found by scanning ten public projects (see [docs/real-code-trial.md](docs/real-code-trial.md)):

- A build only counts as Spring Boot when it uses the `org.springframework.boot` group. A module or artifact named `...-spring-boot-...`, or a Boot version managed in `dependencyManagement` or `pluginManagement`, no longer makes every module of a multi-module build a Spring Boot 4 module. On apache/dubbo this removed 66 `jakarta-ee-namespace` findings on JAX-RS and servlet modules that do not use Spring Boot.
- When the Boot version is unknown and the build pins Java 8 or 11, the scanner assumes Spring Boot 2.7, the last line that runs on them, instead of 4.0.
- `boxed-primitive-constructors` only matches a constructor call with one argument, so a class of your own named `Character` is no longer reported.
- `spring-ai-explicit-tools` no longer reports `ToolCallAdvisor` as removed: Spring AI 2.0 still ships it, deprecated for removal, alongside `ToolCallingAdvisor`.
- `<exclusions>` in a POM are ignored. Excluding `junit:junit` or `log4j:log4j` from a dependency was reported as using them.
- `jjwt-current-api` no longer matches Spring Security's own `SignatureAlgorithm` enum (`JwsHeader.with(SignatureAlgorithm.RS256)`); it looks for JJWT's `signWith(..., SignatureAlgorithm...)`.
- The Spring Boot version is read from a version catalog plugin entry such as `spring-boot = 'org.springframework.boot:4.2.0'`.
- `jackson-java-time-module` applies only on Spring Boot 4. With Jackson 2, outside Boot or on Boot 3 and earlier, a mapper you build yourself still needs `JavaTimeModule`, and the old advice to remove it would have broken `java.time` serialization.

## 0.2.1

- `retired-model-ids`: adds `claude-sonnet-4-5` and `claude-sonnet-4-5-20250929`, retired by Anthropic on 2026-11-30. The guide now lists the next scheduled shutdowns (OpenAI GPT-5 and o3 on 2026-12-11, GPT-4o and GPT-4.1 on 2027-01-14, Claude Opus 4.5 on 2027-01-22). Dates re-checked on 2026-12-06.

## 0.2.0

AI application code on the JVM.

- 17 new guides in three new categories, for 117 guides in 19 categories:
  - `spring-ai` (11): the 1.0 starter names, `@Tool` and `ToolCallback`, chat memory and conversation ids, explicit tools, the removed Azure OpenAI and `AnthropicApi` types, MCP annotation packages, and renamed configuration keys. Guides for Spring AI 2 apply only on Spring Boot 4.
  - `langchain4j` (3): `ChatModel`, `StreamingChatResponseHandler`, `TokenCountEstimator`.
  - `llm` (3): model ids that have been shut down, the archived community OpenAI client, the deprecated Vertex AI `generativeai` package.
- `retired-model-ids` reports OpenAI, Anthropic and Google model ids that no longer answer, in Java strings and in `application.properties` or `application.yml`. Ids with a platform prefix and deployment names are left alone.
- Examples: `legacy-assistant` (15 findings) and `modern-assistant`, which CI builds against Spring AI 2.0.1 on Spring Boot 4.1.

## 0.1.0

First release.

- 100 guides in 16 categories: Java language, JDK APIs, concurrency, Jakarta EE, Spring Boot, Spring Web, Spring Security, Spring Data, testing, Jackson 3, Spring Cloud, messaging, Spring Batch, build, runtime and libraries.
- `LegacyScan.java`: a single-file scanner that runs on any JDK 17 or later with no dependencies. Version-aware, with changed-lines mode, text, JSON and GitHub annotation output, and a self-test that proves every guide against its own examples.
- A Claude Code plugin with a `PostToolUse` hook that checks only the lines the agent just wrote.
- An agent skill (`skills/modern-java-guidance`) for any agent that loads the Agent Skills format.
- Examples: a legacy application as agents tend to write it, the same application written for Spring Boot 4 and Java 25, and a JDK-only file of modern forms.
