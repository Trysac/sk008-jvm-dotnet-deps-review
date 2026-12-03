package io.github.trysac.jvm_dotnet_deps_review;

import java.util.List;
import java.util.Objects;

/** Deterministic JSON and Markdown report serializer for {@link ScanResult}. */
public final class ReportFormatter {

  private ReportFormatter() {}

  /**
   * Formats a {@link ScanResult} in the requested output format using LF line endings.
   *
   * @param result scan result to format
   * @param format desired output format (`JSON` or `MD`)
   * @return formatted report string ending with a newline
   */
  public static String format(ScanResult result, ScanOptions.OutputFormat format) {
    Objects.requireNonNull(result, "result");
    Objects.requireNonNull(format, "format");
    return switch (format) {
      case JSON -> formatJson(result);
      case MD -> formatMarkdown(result);
    };
  }

  /**
   * Formats a {@link ScanResult} as deterministic JSON.
   *
   * @param result scan result
   * @return JSON string
   */
  public static String formatJson(ScanResult result) {
    Objects.requireNonNull(result, "result");
    List<Finding> findings = result.findings();
    StringBuilder sb = new StringBuilder(256 + findings.size() * 160);
    sb.append("{\n");
    sb.append("  \"scannedFiles\": ").append(result.scannedFiles()).append(",\n");
    sb.append("  \"findingCount\": ").append(findings.size()).append(",\n");
    if (findings.isEmpty()) {
      sb.append("  \"findings\": []\n");
    } else {
      sb.append("  \"findings\": [\n");
      for (int i = 0; i < findings.size(); i++) {
        Finding f = findings.get(i);
        sb.append("    {\n");
        sb.append("      \"ruleId\": \"").append(escapeJson(f.ruleId())).append("\",\n");
        sb.append("      \"severity\": \"")
            .append(escapeJson(f.severity().label()))
            .append("\",\n");
        sb.append("      \"file\": \"").append(escapeJson(f.file())).append("\",\n");
        sb.append("      \"line\": ").append(f.line()).append(",\n");
        sb.append("      \"message\": \"").append(escapeJson(f.message())).append("\"\n");
        sb.append("    }");
        if (i + 1 < findings.size()) {
          sb.append(',');
        }
        sb.append('\n');
      }
      sb.append("  ]\n");
    }
    sb.append("}\n");
    return sb.toString();
  }

  /**
   * Formats a {@link ScanResult} as deterministic Markdown.
   *
   * @param result scan result
   * @return Markdown report string
   */
  public static String formatMarkdown(ScanResult result) {
    Objects.requireNonNull(result, "result");
    List<Finding> findings = result.findings();
    StringBuilder sb = new StringBuilder(256 + findings.size() * 120);
    sb.append("# Dependency Review Report\n\n");
    sb.append("- Scanned files: ").append(result.scannedFiles()).append('\n');
    sb.append("- Findings: ").append(findings.size()).append("\n\n");
    if (findings.isEmpty()) {
      sb.append("No findings detected.\n");
      return sb.toString();
    }
    sb.append("| Rule | Severity | Location | Message |\n");
    sb.append("| --- | --- | --- | --- |\n");
    for (Finding f : findings) {
      sb.append("| ")
          .append(f.ruleId())
          .append(" | ")
          .append(f.severity().label())
          .append(" | `")
          .append(f.file())
          .append(':')
          .append(f.line())
          .append("` | ")
          .append(escapeMarkdownCell(f.message()))
          .append(" |\n");
    }
    return sb.toString();
  }

  private static String escapeJson(String input) {
    StringBuilder out = new StringBuilder(input.length() + 8);
    for (int i = 0; i < input.length(); i++) {
      char c = input.charAt(i);
      switch (c) {
        case '"' -> out.append("\\\"");
        case '\\' -> out.append("\\\\");
        case '\n' -> out.append("\\n");
        case '\r' -> out.append("\\r");
        case '\t' -> out.append("\\t");
        default -> out.append(c);
      }
    }
    return out.toString();
  }

  private static String escapeMarkdownCell(String input) {
    return input.replace("|", "\\|").replace("\r", " ").replace("\n", " ");
  }
}
