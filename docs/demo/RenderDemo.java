import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Renders the scanner's text report as a terminal-style SVG, so the README's picture is the real
 * output and not a drawing of it. Run docs/demo/make-demo.sh instead of calling this directly.
 *
 *   java LegacyScan.java scan ... | java RenderDemo.java <window title> <command shown> <description>
 */
public class RenderDemo {

    static final double CHAR = 8.13;   // advance of one 13.5px monospace character
    static final int LINE = 19;
    static final int LEFT = 22;

    static final Pattern FINDING = Pattern.compile("^(\\s+\\d+\\s+)(removed|deprecated|hazard|superseded)(\\s+)(.*?)(\\s\\s\\[[\\w-]+\\])?$");
    static final Pattern SUMMARY = Pattern.compile("^(\\d+ findings? in [^:]+):(.*)$");
    static final Pattern COUNT = Pattern.compile("(\\d+ (?:removed|deprecated|hazard|superseded))");
    static final Pattern CARBON = Pattern.compile("^(Carbon date: [^.]+)(\\..*)$");

    public static void main(String[] args) throws IOException {
        if (args.length != 3) {
            System.err.println("usage: java RenderDemo.java <window title> <command shown> <description>");
            System.exit(64);
        }
        List<String> lines = new String(System.in.readAllBytes(), StandardCharsets.UTF_8).replace("\r", "").strip().lines().toList();
        int longest = ("$ " + args[1]).length();
        for (String l : lines) longest = Math.max(longest, l.length());
        int width = (int) Math.max(1001, Math.ceil(2 * LEFT + longest * CHAR));

        StringBuilder body = new StringBuilder();
        int y = 58;
        body.append(text(y, null, "<tspan class=\"dim\">$</tspan><tspan class=\"b\"> " + esc(args[1]) + "</tspan>"));
        y += 2 * LINE;
        for (String line : lines) {
            if (line.isBlank()) {
                y += LINE;
                continue;
            }
            body.append(render(y, line));
            y += LINE;
        }
        int height = y - LINE + 33;

        StringBuilder svg = new StringBuilder();
        svg.append(String.format("<svg xmlns=\"http://www.w3.org/2000/svg\" viewBox=\"0 0 %d %d\" width=\"%d\" height=\"%d\" role=\"img\" aria-label=\"%s\">%n",
                width, height, width, height, esc(args[2])));
        svg.append("<style>text{font-family:ui-monospace,SFMono-Regular,Menlo,Consolas,\"Liberation Mono\",monospace;font-size:13.5px;fill:#c9d1d9;white-space:pre}")
           .append(".dim{fill:#8b949e}.b{font-weight:700;fill:#f0f6fc}")
           .append(".t{font-family:-apple-system,BlinkMacSystemFont,\"Segoe UI\",Helvetica,Arial,sans-serif;font-size:12.5px;fill:#8b949e}</style>\n");
        svg.append(String.format("<rect width=\"%d\" height=\"%d\" rx=\"10\" fill=\"#0d1117\"/>%n", width, height));
        svg.append(String.format("<rect width=\"%d\" height=\"36\" rx=\"10\" fill=\"#161b22\"/><rect y=\"26\" width=\"%d\" height=\"10\" fill=\"#161b22\"/>%n", width, width));
        svg.append("<circle cx=\"22\" cy=\"18\" r=\"6\" fill=\"#ff5f56\"/><circle cx=\"42\" cy=\"18\" r=\"6\" fill=\"#ffbd2e\"/><circle cx=\"62\" cy=\"18\" r=\"6\" fill=\"#27c93f\"/>\n");
        svg.append(String.format("<text class=\"t\" x=\"%.1f\" y=\"22\" text-anchor=\"middle\">%s</text>%n", width / 2.0, esc(args[0])));
        svg.append(body).append("</svg>\n");
        System.out.print(svg);
    }

    static String render(int y, String line) {
        Matcher f = FINDING.matcher(line);
        if (f.matches()) {
            String tag = f.group(5) == null ? "" : "<tspan class=\"dim\">" + esc(f.group(5)) + "</tspan>";
            return text(y, null, "<tspan class=\"dim\">" + esc(f.group(1)) + "</tspan>" + status(f.group(2), f.group(2))
                    + esc(f.group(3)) + esc(f.group(4)) + tag);
        }
        Matcher s = SUMMARY.matcher(line);
        if (s.matches()) {
            Matcher c = COUNT.matcher(s.group(2));
            StringBuilder rest = new StringBuilder();
            int last = 0;
            while (c.find()) {
                rest.append(esc(s.group(2).substring(last, c.start())));
                rest.append(status(c.group(1).replaceAll("^\\d+ ", ""), c.group(1)));
                last = c.end();
            }
            rest.append(esc(s.group(2).substring(last)));
            return text(y, null, "<tspan class=\"b\">" + esc(s.group(1)) + "</tspan>:" + rest);
        }
        Matcher carbon = CARBON.matcher(line);
        if (carbon.matches()) return text(y, null, "<tspan class=\"b\">" + esc(carbon.group(1)) + "</tspan>" + esc(carbon.group(2)));
        if (line.startsWith(" ") || line.startsWith("Project:") || line.startsWith("Read a guide")) return text(y, "dim", esc(line));
        return text(y, "b", esc(line));   // a file name
    }

    static String status(String kind, String shown) {
        String color = switch (kind) {
            case "removed" -> "#ff7b72";
            case "deprecated" -> "#e3b341";
            case "hazard" -> "#d2a8ff";
            default -> "#79c0ff";
        };
        return "<tspan fill=\"" + color + "\" font-weight=\"700\">" + esc(shown) + "</tspan>";
    }

    static String text(int y, String cls, String content) {
        return "<text" + (cls == null ? "" : " class=\"" + cls + "\"") + " x=\"" + LEFT + "\" y=\"" + y + "\" xml:space=\"preserve\">" + content + "</text>\n";
    }

    static String esc(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }
}
