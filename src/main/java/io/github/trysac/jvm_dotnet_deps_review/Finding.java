package io.github.trysac.jvm_dotnet_deps_review;

import java.util.Comparator;
import java.util.Objects;

/**
 * Immutable record representing a single rule violation found in a dependency file.
 *
 * @param ruleId stable rule identifier such as {@code SK008-R01}
 * @param severity finding severity (`low`, `medium`, `high`)
 * @param file normalized POSIX path relative to the scan root
 * @param line 1-based line number in the file
 * @param message concise description of the issue and remediation hint
 */
public record Finding(String ruleId, Severity severity, String file, int line, String message)
    implements Comparable<Finding> {

  private static final Comparator<Finding> ORDER =
      Comparator.comparing(Finding::file)
          .thenComparingInt(Finding::line)
          .thenComparing(Finding::ruleId)
          .thenComparing(Finding::message);

  /** Validates all fields of the finding. */
  public Finding {
    Objects.requireNonNull(ruleId, "ruleId");
    Objects.requireNonNull(severity, "severity");
    Objects.requireNonNull(file, "file");
    Objects.requireNonNull(message, "message");
    if (line < 1) {
      throw new DepsReviewException("INVALID_LINE", "Line number must be >= 1");
    }
  }

  @Override
  public int compareTo(Finding other) {
    return ORDER.compare(this, other);
  }
}
