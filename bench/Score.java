import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Scores the runs that bench/run.sh produced and writes results.csv and summary.md next to them.
 *
 *   java bench/Score.java ~/mjg-bench-runs/<timestamp>      (run it from the repository folder)
 *
 * For each run it measures three things:
 *  1. Does the project still build? `mvn test-compile` against the real Spring Boot 4 dependencies.
 *     This and the next measure do not depend on this project at all.
 *  2. How many deprecation warnings does javac print for the code? (-Xlint:deprecation,removal)
 *  3. How many findings does the scanner report? This one is NOT independent: the "with" arm's hook
 *     runs the same scanner while the agent works, so the arm is graded by its own tutor. It is
 *     reported because it covers what javac cannot see (build files, Dockerfiles, configuration
 *     keys, model ids), and it is always shown next to the two independent measures.
 *
 * mvn must be on PATH and JAVA_HOME must point to a JDK 25, because the template targets Java 25.
 */
public class Score {

    record Run(String arm, String task, String rep, boolean builds, int javacDeprecations, int removed, int deprecated,
               int hazard, int superseded, int changedFiles, double costUsd, int turns, String stop) {
        int serious() { return removed + deprecated + hazard; }
    }

    static final Pattern STATUS = Pattern.compile("\"status\":\"(removed|deprecated|hazard|superseded)\"");
    static final Pattern JAVAC_DEPRECATION = Pattern.compile("\\.java:\\[\\d+,\\d+\\] .*(has been deprecated|marked for removal)");
    static final Pattern COST = Pattern.compile("\"total_cost_usd\":([0-9.eE+-]+)");
    static final Pattern TURNS = Pattern.compile("\"num_turns\":(\\d+)");
    static final Pattern SUBTYPE = Pattern.compile("\"subtype\":\"([a-z_]+)\"");

    public static void main(String[] args) throws Exception {
        if (args.length != 1) {
            System.err.println("usage: java bench/Score.java <runs dir>   (from the repository folder)");
            System.exit(64);
        }
        Path out = Path.of(args[0]).toAbsolutePath().normalize();
        Path scanner = locateScanner(out);
        List<Run> runs = new ArrayList<>();
        for (String arm : List.of("without", "with")) {
            Path armDir = out.resolve(arm);
            if (!Files.isDirectory(armDir)) continue;
            for (Path taskDir : list(armDir)) {
                if (!Files.isDirectory(taskDir)) continue;
                for (Path runDir : list(taskDir)) {
                    if (!Files.isRegularFile(runDir.resolve("pom.xml"))) continue;
                    System.err.println("scoring " + out.relativize(runDir));
                    runs.add(score(arm, taskDir.getFileName().toString(), runDir, scanner));
                }
            }
        }
        if (runs.isEmpty()) {
            System.err.println("no runs found under " + out);
            System.exit(1);
        }
        Files.writeString(out.resolve("results.csv"), csv(runs));
        Files.writeString(out.resolve("summary.md"), summary(runs, out));
        System.out.print(summary(runs, out));
    }

    static Path locateScanner(Path out) {
        for (Path p = out; p != null; p = p.getParent()) {
            Path candidate = p.resolve("skills/modern-java-guidance/scripts/LegacyScan.java");
            if (Files.isRegularFile(candidate)) return candidate;
        }
        Path here = Path.of("skills/modern-java-guidance/scripts/LegacyScan.java").toAbsolutePath();
        if (Files.isRegularFile(here)) return here;
        throw new IllegalStateException("cannot find LegacyScan.java; run from the repository root");
    }

    static Run score(String arm, String task, Path dir, Path scanner) throws Exception {
        String scan = exec(dir, List.of(java(), scanner.toString(), "scan", dir.toString(), "--format", "json", "--fail-on", "never"));
        int[] byStatus = new int[4];
        Matcher m = STATUS.matcher(scan);
        while (m.find()) {
            switch (m.group(1)) {
                case "removed" -> byStatus[0]++;
                case "deprecated" -> byStatus[1]++;
                case "hazard" -> byStatus[2]++;
                default -> byStatus[3]++;
            }
        }
        Path log = dir.resolveSibling(dir.getFileName() + ".build.log");
        Process build = new ProcessBuilder(mvn(), "-B", "test-compile",
                "-Dmaven.compiler.showDeprecation=true", "-Dmaven.compiler.showWarnings=true")
                .directory(dir.toFile()).redirectErrorStream(true).redirectOutput(log.toFile()).start();
        boolean finished = build.waitFor(15, TimeUnit.MINUTES);
        if (!finished) build.destroyForcibly();
        boolean builds = finished && build.exitValue() == 0;
        int warnings = 0;
        for (String line : Files.readAllLines(log, StandardCharsets.UTF_8)) {
            if (line.startsWith("[WARNING]") && JAVAC_DEPRECATION.matcher(line).find()) warnings++;
        }
        String status = exec(dir, List.of("git", "status", "--porcelain", "--untracked-files=all"));
        int changed = (int) status.lines().filter(l -> !l.isBlank() && !l.contains("target/")).count();

        double cost = Double.NaN;
        int turns = -1;
        String stop = "no transcript";
        Path transcript = dir.resolveSibling(dir.getFileName() + ".jsonl");
        if (Files.isRegularFile(transcript)) {
            String result = null;
            for (String line : Files.readAllLines(transcript, StandardCharsets.UTF_8)) {
                if (line.contains("\"type\":\"result\"")) result = line;
            }
            if (result != null) {
                Matcher c = COST.matcher(result);
                if (c.find()) cost = Double.parseDouble(c.group(1));
                Matcher t = TURNS.matcher(result);
                if (t.find()) turns = Integer.parseInt(t.group(1));
                Matcher s = SUBTYPE.matcher(result);
                stop = s.find() ? s.group(1) : "result";
            } else {
                stop = "no result event";
            }
        }
        return new Run(arm, task, dir.getFileName().toString(), builds, warnings, byStatus[0], byStatus[1], byStatus[2],
                byStatus[3], changed, cost, turns, stop);
    }

    static String java() {
        return Path.of(System.getProperty("java.home"), "bin", "java").toString();
    }

    static String mvn() {
        return System.getProperty("os.name").toLowerCase(Locale.ROOT).contains("win") ? "mvn.cmd" : "mvn";
    }

    static String exec(Path dir, List<String> command) throws IOException, InterruptedException {
        Process p = new ProcessBuilder(command).directory(dir.toFile()).redirectErrorStream(false).start();
        p.getErrorStream().transferTo(java.io.OutputStream.nullOutputStream());
        String text = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        p.waitFor();
        return text;
    }

    static List<Path> list(Path dir) {
        try (Stream<Path> s = Files.list(dir)) {
            return s.sorted().toList();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    static String csv(List<Run> runs) {
        StringBuilder sb = new StringBuilder("arm,task,rep,builds,javac_deprecations,removed,deprecated,hazard,superseded,changed_files,cost_usd,turns,stop\n");
        for (Run r : runs) {
            sb.append(String.join(",", r.arm(), r.task(), r.rep(), String.valueOf(r.builds()), String.valueOf(r.javacDeprecations()),
                    String.valueOf(r.removed()), String.valueOf(r.deprecated()), String.valueOf(r.hazard()),
                    String.valueOf(r.superseded()), String.valueOf(r.changedFiles()),
                    Double.isNaN(r.costUsd()) ? "" : String.format(Locale.ROOT, "%.4f", r.costUsd()),
                    String.valueOf(r.turns()), r.stop())).append('\n');
        }
        return sb.toString();
    }

    static String summary(List<Run> runs, Path out) throws IOException {
        StringBuilder sb = new StringBuilder("# Benchmark results\n\n");
        Path meta = out.resolve("meta.properties");
        if (Files.isRegularFile(meta)) {
            sb.append("```\n").append(Files.readString(meta).strip()).append("\n```\n\n");
        }
        sb.append("Per run, averaged over repetitions. `builds` is the share of runs whose `mvn test-compile` passed. ")
          .append("`javac` is deprecation warnings from the compiler, counted only for runs that build. ")
          .append("`scanner` is removed + deprecated + hazard findings (superseded in brackets); the with arm sees the same scanner while it works, so this column favors it by construction.\n\n");
        sb.append("| Task | Arm | Runs | Builds | javac | Scanner | Cost (USD) |\n|---|---|---|---|---|---|---|\n");
        TreeSet<String> tasks = new TreeSet<>();
        for (Run r : runs) tasks.add(r.task());
        int better = 0, worse = 0, same = 0, compared = 0;
        for (String task : tasks) {
            Map<String, double[]> byArm = new TreeMap<>();
            for (String arm : List.of("without", "with")) {
                List<Run> rs = runs.stream().filter(r -> r.task().equals(task) && r.arm().equals(arm)).toList();
                if (rs.isEmpty()) continue;
                double builds = rs.stream().filter(Run::builds).count() / (double) rs.size();
                List<Run> built = rs.stream().filter(Run::builds).toList();
                double javac = built.isEmpty() ? Double.NaN : built.stream().mapToInt(Run::javacDeprecations).average().orElse(0);
                double serious = rs.stream().mapToInt(Run::serious).average().orElse(0);
                double superseded = rs.stream().mapToInt(Run::superseded).average().orElse(0);
                double cost = rs.stream().mapToDouble(Run::costUsd).filter(d -> !Double.isNaN(d)).average().orElse(Double.NaN);
                byArm.put(arm, new double[] {serious, builds});
                sb.append(String.format(Locale.ROOT, "| %s | %s | %d | %.0f%% | %s | %.1f (%.1f) | %s |%n", task, arm, rs.size(),
                        builds * 100, Double.isNaN(javac) ? "n/a" : String.format(Locale.ROOT, "%.1f", javac), serious, superseded,
                        Double.isNaN(cost) ? "n/a" : String.format(Locale.ROOT, "%.2f", cost)));
            }
            if (byArm.size() == 2) {
                compared++;
                int cmp = Double.compare(byArm.get("with")[1], byArm.get("without")[1]);
                if (cmp > 0) better++; else if (cmp < 0) worse++; else same++;
            }
        }
        sb.append('\n');
        for (String arm : List.of("without", "with")) {
            List<Run> rs = runs.stream().filter(r -> r.arm().equals(arm)).toList();
            if (rs.isEmpty()) continue;
            long builds = rs.stream().filter(Run::builds).count();
            double cost = rs.stream().mapToDouble(Run::costUsd).filter(d -> !Double.isNaN(d)).sum();
            sb.append(String.format(Locale.ROOT, "- **%s:** %d of %d runs build; %d javac deprecation warnings in the runs that build; %d scanner findings (removed %d, deprecated %d, hazard %d), %d superseded; %d runs stopped early; total cost %.2f USD.%n",
                    arm, builds, rs.size(), rs.stream().filter(Run::builds).mapToInt(Run::javacDeprecations).sum(),
                    rs.stream().mapToInt(Run::serious).sum(), rs.stream().mapToInt(Run::removed).sum(),
                    rs.stream().mapToInt(Run::deprecated).sum(), rs.stream().mapToInt(Run::hazard).sum(),
                    rs.stream().mapToInt(Run::superseded).sum(),
                    rs.stream().filter(r -> !r.stop().equals("success")).count(), cost));
        }
        if (compared > 0) {
            sb.append(String.format(Locale.ROOT, "%nBuild rate by task, with against without: better on %d, worse on %d, the same on %d of %d tasks. ",
                    better, worse, same, compared));
            int n = better + worse;
            if (n > 0) {
                sb.append(String.format(Locale.ROOT, "Two-sided sign test over the tasks that differ: p = %.3f.%n", signTest(Math.max(better, worse), n)));
            } else {
                sb.append("No task differs, so there is nothing to test.\n");
            }
        }
        return sb.toString();
    }

    /** Two-sided exact sign test: the chance of a split at least this uneven among n fair coin flips. */
    static double signTest(int k, int n) {
        double tail = 0;
        for (int i = k; i <= n; i++) tail += choose(n, i) / Math.pow(2, n);
        return Math.min(1, 2 * tail);
    }

    static double choose(int n, int k) {
        double c = 1;
        for (int i = 1; i <= k; i++) c = c * (n - k + i) / i;
        return c;
    }
}
