package io.github.trysac.jvm_dotnet_deps_review;

import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.Objects;
import java.util.Optional;

/**
 * Command-line entry point for {@code jvm-dotnet-deps-review}.
 *
 * <p>Usage: {@code jvm-dotnet-deps-review scan <path> [--format json|md] [--popular names.txt]
 * [--fail-on low|medium|high|error]}.
 *
 * <p>Exit codes: {@code 0} when no findings match the fail-on threshold, {@code 1} when findings
 * exist at or above the threshold, and {@code 2} on command-line or input errors.
 */
public final class Cli {

  private static final String USAGE =
      "Usage: jvm-dotnet-deps-review scan <path> [--format json|md] [--popular <file>] [--fail-on low|medium|high|error]";

  private Cli() {}

  /**
   * Main JVM entry point.
   *
   * @param args command-line arguments
   */
  public static void main(String[] args) {
    PrintWriter out = new PrintWriter(System.out, true, StandardCharsets.UTF_8);
    PrintWriter err = new PrintWriter(System.err, true, StandardCharsets.UTF_8);
    int code = execute(args, out, err);
    out.flush();
    err.flush();
    if (code != 0) {
      System.exit(code);
    }
  }

  /**
   * Executes the CLI with injected output writers for deterministic testing.
   *
   * @param args CLI arguments
   * @param out standard output writer
   * @param err standard error writer
   * @return exit code (`0`, `1`, or `2`)
   */
  public static int execute(String[] args, PrintWriter out, PrintWriter err) {
    Objects.requireNonNull(args, "args");
    Objects.requireNonNull(out, "out");
    Objects.requireNonNull(err, "err");

    if (args.length == 0) {
      err.println(USAGE);
      return 2;
    }
    if (args.length == 1 && (args[0].equals("--help") || args[0].equals("-h"))) {
      out.println(USAGE);
      return 0;
    }

    try {
      ScanOptions options = parseArgs(args);
      PopularPackages popular =
          options.popularFile().map(PopularPackages::fromFile).orElseGet(PopularPackages::defaults);
      DepsScanner scanner = new DepsScanner(popular);
      ScanResult result = scanner.scan(options.targetPath());
      String rendered = ReportFormatter.format(result, options.format());
      out.print(rendered);
      out.flush();
      return result.hasFailingFindings(options.failOn()) ? 1 : 0;
    } catch (DepsReviewException e) {
      err.println("Error [" + e.code() + "]: " + e.getMessage());
      err.println(USAGE);
      return 2;
    }
  }

  /**
   * Parses CLI arguments into {@link ScanOptions}.
   *
   * @param args raw CLI arguments
   * @return validated {@link ScanOptions}
   * @throws DepsReviewException on invalid flags or missing arguments
   */
  public static ScanOptions parseArgs(String[] args) {
    Objects.requireNonNull(args, "args");
    if (args.length < 2 || !args[0].equals("scan")) {
      throw new DepsReviewException("USAGE_ERROR", "Expected 'scan <path>' subcommand");
    }

    Path targetPath = null;
    ScanOptions.OutputFormat format = ScanOptions.OutputFormat.MD;
    Optional<Path> popularFile = Optional.empty();
    Severity failOn = Severity.LOW;

    int i = 1;
    while (i < args.length) {
      String token = args[i];
      if (token == null || token.isBlank()) {
        throw new BlankInputException();
      }
      switch (token) {
        case "--format" -> {
          if (i + 1 >= args.length) {
            throw new DepsReviewException("MISSING_ARG", "Missing value for --format");
          }
          format = ScanOptions.OutputFormat.parse(args[++i]);
        }
        case "--format json" -> {
          format = ScanOptions.OutputFormat.JSON;
        }
        case "--format md" -> {
          format = ScanOptions.OutputFormat.MD;
        }
        case "--popular" -> {
          if (i + 1 >= args.length) {
            throw new DepsReviewException("MISSING_ARG", "Missing value for --popular");
          }
          popularFile = Optional.of(Path.of(args[++i]));
        }
        case "--fail-on" -> {
          if (i + 1 >= args.length) {
            throw new DepsReviewException("MISSING_ARG", "Missing value for --fail-on");
          }
          failOn = Severity.parse(args[++i]);
        }
        default -> {
          if (token.startsWith("-")) {
            throw new DepsReviewException("UNKNOWN_FLAG", "Unknown option: " + token);
          }
          if (targetPath != null) {
            throw new DepsReviewException("EXTRA_ARG", "Unexpected extra path argument: " + token);
          }
          targetPath = Path.of(token);
        }
      }
      i++;
    }

    if (targetPath == null) {
      throw new DepsReviewException("MISSING_PATH", "Missing <path> argument for scan");
    }
    return new ScanOptions(targetPath, format, popularFile, failOn);
  }
}
