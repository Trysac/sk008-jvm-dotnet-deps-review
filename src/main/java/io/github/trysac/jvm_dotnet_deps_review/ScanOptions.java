package io.github.trysac.jvm_dotnet_deps_review;

import java.nio.file.Path;
import java.util.Objects;
import java.util.Optional;

/**
 * Configuration options for running a dependency review scan.
 *
 * @param targetPath file or directory to scan
 * @param format output format (`json` or `md`)
 * @param popularFile optional custom file of popular package names
 * @param failOn minimum severity that causes the CLI to return exit code 1
 */
public record ScanOptions(
    Path targetPath, OutputFormat format, Optional<Path> popularFile, Severity failOn) {

  /** Output serialization formats supported by the CLI. */
  public enum OutputFormat {
    /** Machine-readable JSON report. */
    JSON,
    /** Human-readable Markdown report. */
    MD;

    /**
     * Parses a format string (`json` or `md`).
     *
     * @param raw format string
     * @return parsed {@link OutputFormat}
     * @throws DepsReviewException if {@code raw} is not `json` or `md`
     */
    public static OutputFormat parse(String raw) {
      Objects.requireNonNull(raw, "raw");
      return switch (raw.strip().toLowerCase(java.util.Locale.ROOT)) {
        case "json" -> JSON;
        case "md", "markdown" -> MD;
        default ->
            throw new DepsReviewException("INVALID_FORMAT", "Unsupported --format value: " + raw);
      };
    }
  }

  /** Validates non-null record components. */
  public ScanOptions {
    Objects.requireNonNull(targetPath, "targetPath");
    Objects.requireNonNull(format, "format");
    Objects.requireNonNull(popularFile, "popularFile");
    Objects.requireNonNull(failOn, "failOn");
  }

  /**
   * Creates default scan options for a path (`md` format, default popular list, `low` threshold so
   * any finding returns exit code 1 unless overridden).
   *
   * @param targetPath directory or file to scan
   * @return default {@link ScanOptions}
   */
  public static ScanOptions defaults(Path targetPath) {
    return new ScanOptions(targetPath, OutputFormat.MD, Optional.empty(), Severity.LOW);
  }
}
