package io.github.trysac.jvm_dotnet_deps_review;

import java.util.Locale;
import java.util.Objects;

/** Text normalization and edit-distance utilities. */
public final class Text {

  /** Maximum length accepted for single-token normalization or comparison. */
  public static final int MAX_TOKEN_LENGTH = 512;

  private Text() {}

  /**
   * Trims surrounding whitespace and lower-cases the text.
   *
   * @param input the text to normalize
   * @return the trimmed, lower-cased text
   * @throws BlankInputException when nothing is left after trimming, instead of an empty string
   * @throws DepsReviewException when {@code input} exceeds {@link #MAX_TOKEN_LENGTH}
   * @throws NullPointerException when {@code input} is null
   */
  public static String normalize(String input) {
    Objects.requireNonNull(input, "input");
    if (input.length() > MAX_TOKEN_LENGTH) {
      throw new DepsReviewException("INPUT_TOO_LARGE", "input exceeds maximum token length");
    }
    String trimmed = input.strip();
    if (trimmed.isEmpty()) {
      throw new BlankInputException();
    }
    return trimmed.toLowerCase(Locale.ROOT);
  }

  /**
   * Computes the Levenshtein edit distance between two strings, capped at {@link
   * #MAX_TOKEN_LENGTH}.
   *
   * @param left first string
   * @param right second string
   * @return non-negative edit distance
   */
  public static int editDistance(String left, String right) {
    Objects.requireNonNull(left, "left");
    Objects.requireNonNull(right, "right");
    if (left.length() > MAX_TOKEN_LENGTH || right.length() > MAX_TOKEN_LENGTH) {
      throw new DepsReviewException("INPUT_TOO_LARGE", "token exceeds maximum length");
    }
    String a = left.toLowerCase(Locale.ROOT);
    String b = right.toLowerCase(Locale.ROOT);
    int n = a.length();
    int m = b.length();
    if (n == 0) {
      return m;
    }
    if (m == 0) {
      return n;
    }
    int[] prev = new int[m + 1];
    int[] curr = new int[m + 1];
    for (int j = 0; j <= m; j++) {
      prev[j] = j;
    }
    for (int i = 1; i <= n; i++) {
      curr[0] = i;
      char ca = a.charAt(i - 1);
      for (int j = 1; j <= m; j++) {
        int cost = (ca == b.charAt(j - 1)) ? 0 : 1;
        int deletion = prev[j] + 1;
        int insertion = curr[j - 1] + 1;
        int substitution = prev[j - 1] + cost;
        curr[j] = Math.min(Math.min(deletion, insertion), substitution);
      }
      int[] swap = prev;
      prev = curr;
      curr = swap;
    }
    return prev[m];
  }
}
