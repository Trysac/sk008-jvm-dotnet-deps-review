package io.github.trysac.jvm_dotnet_deps_review;

import java.util.List;
import java.util.Objects;

/**
 * Immutable result of scanning a directory or manifest file.
 *
 * @param scannedFiles number of dependency or lock files inspected
 * @param findings deterministically sorted list of findings
 */
public record ScanResult(int scannedFiles, List<Finding> findings) {

  /** Makes a defensive, sorted copy of findings. */
  public ScanResult {
    if (scannedFiles < 0) {
      throw new DepsReviewException("INVALID_COUNT", "scannedFiles must be non-negative");
    }
    Objects.requireNonNull(findings, "findings");
    findings = findings.stream().sorted().toList();
  }

  /**
   * Checks whether any finding meets or exceeds the given severity threshold.
   *
   * @param failOn minimum severity threshold
   * @return true if at least one finding meets the threshold
   */
  public boolean hasFailingFindings(Severity failOn) {
    Objects.requireNonNull(failOn, "failOn");
    for (Finding finding : findings) {
      if (finding.severity().meetsThreshold(failOn)) {
        return true;
      }
    }
    return false;
  }
}
