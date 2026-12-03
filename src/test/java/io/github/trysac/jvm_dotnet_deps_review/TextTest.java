package io.github.trysac.jvm_dotnet_deps_review;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/** Tests of {@link Text} utilities. */
class TextTest {

  @ParameterizedTest
  @CsvSource(
      delimiter = '|',
      value = {"'  Hello World '|hello world", "ABC|abc", "'\tx\n'|x"})
  void trimsAndLowercases(String input, String want) {
    assertEquals(want, Text.normalize(input));
  }

  @ParameterizedTest
  @ValueSource(strings = {"", "   ", "\t\n"})
  void rejectsBlankInput(String input) {
    BlankInputException error =
        assertThrows(BlankInputException.class, () -> Text.normalize(input));
    assertEquals("input is blank", error.getMessage());
    assertEquals("BLANK_INPUT", error.code());
  }

  @Test
  void rejectsNullAndOversizedInput() {
    assertThrows(NullPointerException.class, () -> Text.normalize(null));
    String huge = "a".repeat(Text.MAX_TOKEN_LENGTH + 1);
    DepsReviewException ex = assertThrows(DepsReviewException.class, () -> Text.normalize(huge));
    assertEquals("INPUT_TOO_LARGE", ex.code());
    assertThrows(DepsReviewException.class, () -> Text.editDistance(huge, "abc"));
  }

  @Test
  void computesLevenshteinDistance() {
    assertEquals(0, Text.editDistance("Newtonsoft.Json", "newtonsoft.json"));
    assertEquals(1, Text.editDistance("Newtonsoft.Jsn", "Newtonsoft.Json"));
    assertEquals(4, Text.editDistance("", "test"));
    assertEquals(4, Text.editDistance("test", ""));
  }
}
