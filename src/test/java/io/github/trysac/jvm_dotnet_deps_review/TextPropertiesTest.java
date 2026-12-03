package io.github.trysac.jvm_dotnet_deps_review;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Locale;
import net.jqwik.api.Assume;
import net.jqwik.api.ForAll;
import net.jqwik.api.Property;
import net.jqwik.api.constraints.StringLength;

/** Property-based tests for {@link Text} and {@link DepsScanner}. */
class TextPropertiesTest {

  @Property
  void normalizedTextHasNoSurroundingWhitespaceAndIsLowerCase(
      @ForAll @StringLength(max = 200) String input) {
    Assume.that(!input.isBlank());
    String result = Text.normalize(input);
    assertFalse(result.isEmpty());
    assertEquals(result.strip(), result);
    assertEquals(result.toLowerCase(Locale.ROOT), result);
  }

  @Property
  void normalizeIsIdempotent(@ForAll @StringLength(max = 200) String input) {
    Assume.that(!input.isBlank());
    String once = Text.normalize(input);
    assertEquals(once, Text.normalize(once));
  }

  @Property
  void editDistanceIsSymmetric(
      @ForAll @StringLength(max = 60) String a, @ForAll @StringLength(max = 60) String b) {
    int ab = Text.editDistance(a, b);
    int ba = Text.editDistance(b, a);
    assertEquals(ab, ba);
    assertTrue(ab >= 0);
  }
}
