# Scanning ten public projects: false positives

On 27 December 2026 the scanner was run over ten public Java projects to find the places where it is wrong. This page lists what it found, what was fixed, and what is still open. The run, the reading of findings and this write-up were done by an AI coding agent (Claude Code) and reviewed by the maintainer.

## What was scanned

Shallow clones of the default branch, scanned with `scan <dir> --format json --fail-on never` on JDK 21, four cores.

| Project | Commit | Kind | Files scanned | Time |
|---|---|---|---|---|
| [spring-projects/spring-petclinic](https://github.com/spring-projects/spring-petclinic) | `3be767b` | Spring Boot 4.2 app | 80 | 0.4 s |
| [macrozheng/mall](https://github.com/macrozheng/mall) | `dcaa93b` | Spring Boot 3.5 app | 552 | 1.2 s |
| [halo-dev/halo](https://github.com/halo-dev/halo) | `fa2493a` | Spring Boot 4.2 app, Gradle | 1,746 | 7.4 s |
| [sqshq/piggymetrics](https://github.com/sqshq/piggymetrics) | `6bb2cf9` | Spring Boot 2.0 microservices, last changed 2021 | 151 | 0.4 s |
| [google/guava](https://github.com/google/guava) | `8828ed0` | Library, Java 8 | 3,226 | 6.8 s |
| [apache/commons-lang](https://github.com/apache/commons-lang) | `9f8fbc0` | Library, Java 8 | 673 | 3.4 s |
| [spring-projects/spring-ai](https://github.com/spring-projects/spring-ai) | `5108ce5` | Framework, Spring AI 2 on Boot 4.2 | 3,087 | 7.0 s |
| [langchain4j/langchain4j](https://github.com/langchain4j/langchain4j) | `957ea92` | Library, no Spring Boot | 4,654 | 8.1 s |
| [apache/dubbo](https://github.com/apache/dubbo) | `0d6665e` | Framework, Java 8 to 21, Spring Boot 2 and 3 modules | 4,588 | 5.6 s |
| [junit-team/junit-framework](https://github.com/junit-team/junit-framework) | `d33f479` | JUnit 5 and 6, includes the JUnit 4 vintage engine | 1,914 | 2.6 s |

The four applications are what the scanner is built for. The six libraries and frameworks are there because they are hard cases: they keep old APIs on purpose, mix Java levels, and are full of names that look like legacy patterns.

## How findings were judged

Every rule that produced a finding was sampled: up to 8 findings chosen at random, or all of them when there were 12 or fewer, about 260 findings in all, each read in its file. A finding was put in one of three groups:

- **Wrong**: the scanner is mistaken. The code is not the pattern, the project's versions were misread, or the advice would not compile on the project's versions.
- **Deliberate**: the pattern is really there, but the project keeps it on purpose, for example a library that supports JUnit 4 or a test that exercises a deprecated API.
- **Right**: the pattern is there and the advice applies.

Where a sample turned up a wrong finding, all findings of that rule in that project were checked, so the counts below are exact, not estimates.

## Results

| | Before the fixes | After |
|---|---|---|
| Findings | 3,748 | 3,616 |
| `removed` findings, which fail a build by default | 246 | 171 |
| Distinct causes of wrong findings | 9 | 2 |

### Wrong findings that are fixed

| Rule | Wrong / total in the trial | Example | Cause |
|---|---|---|---|
| Spring Boot detection (several rules) | 101 of 305 findings on dubbo | `import javax.ws.rs.core.Response;` in dubbo's JAX-RS plugin reported as `removed` | Any build file that contained the text `spring-boot` made every module below it a Spring Boot module, assumed to be Boot 4.0. In dubbo that text was in module names (`dubbo-spring-boot-autoconfigure`) and in `dependencyManagement`. Now only the `org.springframework.boot` group counts, managed versions do not, and a build pinned to Java 8 or 11 is assumed to be on Boot 2.7 at most |
| `boxed-primitive-constructors` | 18 of 35 | `new Character('A', 10, true, false, true, true)`, spring-ai's own PDF `Character` class | Matched a constructor with any number of arguments. Wrapper constructors take one |
| `spring-ai-explicit-tools` | 4 of 4 | `class ToolCallAdvisor extends ToolCallingAdvisor` | `ToolCallAdvisor` was listed as removed in Spring AI 2.0. It still ships in 2.0.0 and 2.0.1, deprecated for removal |
| `jjwt-current-api` | 5 of 5 | `JwsHeader.with(SignatureAlgorithm.RS256)` in halo | Matched Spring Security's own `SignatureAlgorithm` enum. Now only JJWT's `signWith(..., SignatureAlgorithm...)` matches |
| `jackson-java-time-module` | 3 of 5 | `.addModule(new JavaTimeModule())` in dubbo's Jackson 2 code | Without Spring Boot 4 the module is still needed. The rule now applies only on Boot 4 |
| `junit-jupiter`, `log4j-1` | 2 | `<exclusion><artifactId>junit</artifactId></exclusion>` in langchain4j | An exclusion was read as a dependency. `<exclusions>` in a POM are now ignored |
| Version catalog | 0 findings, wrong header | halo reported as "Spring Boot 4.0 (assumed)" | `spring-boot = 'org.springframework.boot:4.2.0'` in `libs.versions.toml` was not read. Now it is |

Each fix has a test in `tests/run.sh` that fails without it.

### Wrong findings that are still open

| Rule | Wrong / total | Example | Why it is not fixed yet |
|---|---|---|---|
| `standard-charsets` | 8 of 12 | `URLDecoder.decode(value, "UTF-8")` in dubbo, which targets Java 8 | The `URLDecoder.decode(String, Charset)` overload needs Java 10. The guide says so in its notes, but a guide has one version condition for all its detectors, and the rest of it is right on Java 7. The fix is to move the `URLEncoder` and `URLDecoder` part into its own guide with `applies: java>=10` |
| Spring Boot 4 assumed when the version is unknown | 8 on dubbo (`jackson-3-packages` 3, `jspecify-null-safety` 4, `relocated-artifacts` 1) | `import org.springframework.lang.Nullable;` in dubbo's Spring 6 module | The module's Boot version comes from a BOM the scanner cannot see, so it assumes the current release. This is the documented behavior, and the report says "(assumed)". A `.modern-java` file with `boot=3.5` fixes it for a project |

### Deliberate findings

These are correct matches that the project keeps on purpose. They are the bulk of the findings in the libraries, and they are why the scanner is aimed at application code and at the lines an agent just wrote.

- **junit-framework**: all 129 `junit-jupiter` findings are in the JUnit 4 vintage engine, the migration support module and their tests.
- **guava**: 327 `guava-jdk-equivalents` findings are Guava's own `Function`, `Predicate` and `Optional`. The 17 `boxed-primitive-constructors` and 8 `finalizers` findings are test utilities that need a fresh object or a finalizer.
- **commons-lang**: `StringBuffer`, `Date` and `Calendar` in tests of methods that take those types.
- **spring-ai and langchain4j**: 133 of 162 `retired-model-ids` findings are dummy model names in tests that never call a provider. The rest are model-name enums that list retired ids. The 9 `langchain4j-streaming-handler` and 13 `google-genai-sdk` findings are adapters for the old APIs.

### Rules with no wrong findings in the sample

The rules not named above, such as `request-mapping-shortcuts`, `constructor-injection`, `stream-to-list`, `spring-security-oauth-legacy` and `url-constructors`, had no wrong finding in the sample. On the four applications every sampled finding was right. Many of these rules are `superseded`, which is advice: `new StringBuffer()` can be deliberate where several threads append, and a fixed thread pool can be deliberate where it limits concurrency. The scanner cannot see intent, so `--min deprecated` hides that tier.

## What this trial does not show

- It measures wrong findings, not missed ones. A pattern the scanner does not know about is not counted anywhere here.
- About 260 of 3,616 findings were read. A rule with a rare kind of wrong finding could still have one in the unread part.
- The judgments are one reviewer's. They are listed with examples so that they can be checked.
- It ran on Linux and JDK 21 only.

To repeat it, clone a project at the commit above and run:

```sh
java skills/modern-java-guidance/scripts/LegacyScan.java scan <project> --format json --fail-on never
```
