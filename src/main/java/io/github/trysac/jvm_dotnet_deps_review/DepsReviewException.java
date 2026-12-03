package io.github.trysac.jvm_dotnet_deps_review;

import java.util.Objects;

/**
 * Base exception thrown by {@code jvm-dotnet-deps-review} with a stable machine-readable error
 * code.
 */
public class DepsReviewException extends IllegalArgumentException {

  private static final long serialVersionUID = 1L;
  private static final int MAX_MESSAGE_LENGTH = 200;

  private final String code;

  /**
   * Creates a new exception with a machine-readable code and sanitized message.
   *
   * @param code stable machine-readable error code
   * @param message descriptive message (truncated to 200 characters)
   */
  public DepsReviewException(String code, String message) {
    super(sanitize(message));
    this.code = Objects.requireNonNull(code, "code");
  }

  /**
   * Creates a new exception with a machine-readable code, sanitized message, and root cause.
   *
   * @param code stable machine-readable error code
   * @param message descriptive message (truncated to 200 characters)
   * @param cause underlying exception
   */
  public DepsReviewException(String code, String message, Throwable cause) {
    super(sanitize(message), cause);
    this.code = Objects.requireNonNull(code, "code");
  }

  /**
   * Returns the stable machine-readable error code.
   *
   * @return the error code
   */
  public String code() {
    return code;
  }

  private static String sanitize(String message) {
    if (message == null) {
      return "error";
    }
    String singleLine = message.replace('\r', ' ').replace('\n', ' ').strip();
    if (singleLine.length() <= MAX_MESSAGE_LENGTH) {
      return singleLine;
    }
    return singleLine.substring(0, MAX_MESSAGE_LENGTH);
  }
}
