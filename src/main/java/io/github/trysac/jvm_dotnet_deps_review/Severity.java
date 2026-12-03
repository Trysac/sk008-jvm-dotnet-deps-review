package io.github.trysac.jvm_dotnet_deps_review;

import java.util.Locale;
import java.util.Objects;

/** Severity level of a dependency review finding. */
public enum Severity {
  /** Informational or low-impact finding. */
  LOW(1, "low"),
  /** Medium-impact supply-chain or hygiene risk. */
  MEDIUM(2, "medium"),
  /** High-impact or critical security/reproducibility risk. */
  HIGH(3, "high"),
  /** Alias level matching high/error severity threshold. */
  ERROR(3, "error");

  private final int weight;
  private final String label;

  Severity(int weight, String label) {
    this.weight = weight;
    this.label = label;
  }

  /**
   * Returns the numeric rank used for threshold comparisons.
   *
   * @return integer rank (1 = low, 2 = medium, 3 = high/error)
   */
  public int weight() {
    return weight;
  }

  /**
   * Returns the canonical lowercase label.
   *
   * @return lowercase label
   */
  public String label() {
    return label;
  }

  /**
   * Checks whether this severity meets or exceeds the given threshold.
   *
   * @param threshold minimum severity required to trigger a failure
   * @return true if this severity is at least as severe as {@code threshold}
   */
  public boolean meetsThreshold(Severity threshold) {
    Objects.requireNonNull(threshold, "threshold");
    return this.weight >= threshold.weight;
  }

  /**
   * Parses a severity name (`low`, `medium`, `high`, or `error`).
   *
   * @param value text to parse
   * @return parsed {@link Severity}
   * @throws DepsReviewException if {@code value} is unknown
   */
  public static Severity parse(String value) {
    Objects.requireNonNull(value, "value");
    String normalized = value.strip().toLowerCase(Locale.ROOT);
    return switch (normalized) {
      case "low" -> LOW;
      case "medium" -> MEDIUM;
      case "high" -> HIGH;
      case "error" -> ERROR;
      default ->
          throw new DepsReviewException(
              "INVALID_SEVERITY", "Unsupported --fail-on value: " + normalized);
    };
  }
}
