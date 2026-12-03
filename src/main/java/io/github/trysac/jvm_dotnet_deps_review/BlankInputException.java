package io.github.trysac.jvm_dotnet_deps_review;

/** Thrown when a required text input is empty or contains only whitespace. */
public final class BlankInputException extends DepsReviewException {

  private static final long serialVersionUID = 1L;

  /** Creates a new {@code BlankInputException} with code {@code BLANK_INPUT}. */
  public BlankInputException() {
    super("BLANK_INPUT", "input is blank");
  }
}
