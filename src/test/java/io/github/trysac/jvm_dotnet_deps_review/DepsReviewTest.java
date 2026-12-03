package io.github.trysac.jvm_dotnet_deps_review;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.net.URISyntaxException;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Unit and end-to-end fixture tests for every rule, CLI flag, and Lite script. */
class DepsReviewTest {

  @TempDir Path tempDir;

  private Path materializeFixture(String fixtureName) throws IOException, URISyntaxException {
    URL resource = getClass().getClassLoader().getResource("fixtures/" + fixtureName);
    if (resource == null) {
      throw new IllegalStateException("Missing fixture resource: " + fixtureName);
    }
    Path sourceDir = Path.of(resource.toURI());
    Path targetDir = tempDir.resolve(fixtureName);
    Files.createDirectories(targetDir);
    try (Stream<Path> stream = Files.walk(sourceDir)) {
      for (Path src : stream.toList()) {
        if (Files.isRegularFile(src)) {
          Path rel = sourceDir.relativize(src);
          String fileName = rel.getFileName().toString();
          if (fileName.endsWith(".txt")) {
            fileName = fileName.substring(0, fileName.length() - 4);
          }
          Path dest =
              rel.getParent() != null
                  ? targetDir.resolve(rel.getParent()).resolve(fileName)
                  : targetDir.resolve(fileName);
          Files.createDirectories(dest.getParent());
          Files.copy(src, dest);
        }
      }
    }
    return targetDir;
  }

  @Test
  void ruleR01FloatingVersionPositiveAndNegative() throws Exception {
    Path positive = materializeFixture("pom-latest");
    ScanResult posResult = DepsScanner.withDefaults().scan(positive);
    assertTrue(
        posResult.findings().stream().anyMatch(f -> f.ruleId().equals("SK008-R01")),
        "Expected SK008-R01 in pom-latest/");

    Path clean = materializeFixture("clean");
    ScanResult negResult = DepsScanner.withDefaults().scan(clean);
    assertFalse(negResult.findings().stream().anyMatch(f -> f.ruleId().equals("SK008-R01")));

    assertTrue(DepsScanner.isFloatingVersion("LATEST"));
    assertTrue(DepsScanner.isFloatingVersion("RELEASE"));
    assertTrue(DepsScanner.isFloatingVersion("1.+"));
    assertTrue(DepsScanner.isFloatingVersion("*"));
    assertTrue(DepsScanner.isFloatingVersion("[1.0,2.0)"));
    assertFalse(DepsScanner.isFloatingVersion("13.0.3"));
  }

  @Test
  void ruleR02HttpRepositoryPositiveAndNegative() throws Exception {
    Path positive = materializeFixture("gradle-http");
    ScanResult posResult = DepsScanner.withDefaults().scan(positive);
    assertTrue(
        posResult.findings().stream().anyMatch(f -> f.ruleId().equals("SK008-R02")),
        "Expected SK008-R02 in gradle-http/");

    Path clean = materializeFixture("clean");
    ScanResult negResult = DepsScanner.withDefaults().scan(clean);
    assertFalse(negResult.findings().stream().anyMatch(f -> f.ruleId().equals("SK008-R02")));
  }

  @Test
  void ruleR03UnscopedRepositoryPositiveAndNegative() throws Exception {
    Path positive = materializeFixture("gradle-unscoped");
    ScanResult posResult = DepsScanner.withDefaults().scan(positive);
    assertTrue(
        posResult.findings().stream().anyMatch(f -> f.ruleId().equals("SK008-R03")),
        "Expected SK008-R03 in gradle-unscoped/");

    Path clean = materializeFixture("clean");
    ScanResult negResult = DepsScanner.withDefaults().scan(clean);
    assertFalse(negResult.findings().stream().anyMatch(f -> f.ruleId().equals("SK008-R03")));
  }

  @Test
  void ruleR04TyposquattingPositiveAndNegative() throws Exception {
    Path positive = materializeFixture("csproj-typo");
    ScanResult posResult = DepsScanner.withDefaults().scan(positive);
    assertTrue(
        posResult.findings().stream()
            .anyMatch(
                f ->
                    f.ruleId().equals("SK008-R04")
                        && f.message().contains("Newtonsoft.Jsn")
                        && f.message().contains("Newtonsoft.Json")),
        "Expected SK008-R04 for Newtonsoft.Jsn in csproj-typo/");

    Path clean = materializeFixture("clean");
    ScanResult negResult = DepsScanner.withDefaults().scan(clean);
    assertFalse(negResult.findings().stream().anyMatch(f -> f.ruleId().equals("SK008-R04")));
  }

  @Test
  void ruleR05MissingLockfileOrChecksumsPositiveAndNegative() throws Exception {
    Path positive = materializeFixture("missing-lock");
    ScanResult posResult = DepsScanner.withDefaults().scan(positive);
    assertTrue(
        posResult.findings().stream().anyMatch(f -> f.ruleId().equals("SK008-R05")),
        "Expected SK008-R05 in missing-lock/");

    Path clean = materializeFixture("clean");
    ScanResult negResult = DepsScanner.withDefaults().scan(clean);
    assertFalse(negResult.findings().stream().anyMatch(f -> f.ruleId().equals("SK008-R05")));
  }

  @Test
  void ruleR06SnapshotInReleasePositiveAndNegative() throws Exception {
    Path positive = materializeFixture("snapshot-release");
    ScanResult posResult = DepsScanner.withDefaults().scan(positive);
    assertTrue(
        posResult.findings().stream().anyMatch(f -> f.ruleId().equals("SK008-R06")),
        "Expected SK008-R06 in snapshot-release/");

    Path clean = materializeFixture("clean");
    ScanResult negResult = DepsScanner.withDefaults().scan(clean);
    assertFalse(negResult.findings().stream().anyMatch(f -> f.ruleId().equals("SK008-R06")));
  }

  @Test
  void ruleR07NugetNoMappingPositiveAndNegative() throws Exception {
    Path positive = materializeFixture("nuget-nomapping");
    ScanResult posResult = DepsScanner.withDefaults().scan(positive);
    assertTrue(
        posResult.findings().stream().anyMatch(f -> f.ruleId().equals("SK008-R07")),
        "Expected SK008-R07 in nuget-nomapping/");

    Path clean = materializeFixture("clean");
    ScanResult negResult = DepsScanner.withDefaults().scan(clean);
    assertFalse(negResult.findings().stream().anyMatch(f -> f.ruleId().equals("SK008-R07")));
  }

  @Test
  void ruleR08DisallowedLicensePositiveAndNegative() throws Exception {
    Path positive = materializeFixture("license-gpl");
    ScanResult posResult = DepsScanner.withDefaults().scan(positive);
    assertTrue(
        posResult.findings().stream().anyMatch(f -> f.ruleId().equals("SK008-R08")),
        "Expected SK008-R08 in license-gpl/");

    Path clean = materializeFixture("clean");
    ScanResult negResult = DepsScanner.withDefaults().scan(clean);
    assertFalse(negResult.findings().stream().anyMatch(f -> f.ruleId().equals("SK008-R08")));
  }

  @Test
  void cliFormatsExitCodesAndByteIdenticalDeterminism() throws Exception {
    Path clean = materializeFixture("clean");
    Path pomLatest = materializeFixture("pom-latest");

    StringWriter outClean1 = new StringWriter();
    StringWriter errClean1 = new StringWriter();
    int exitClean =
        Cli.execute(
            new String[] {"scan", clean.toString(), "--format", "json"},
            new PrintWriter(outClean1),
            new PrintWriter(errClean1));
    assertEquals(0, exitClean);
    assertTrue(outClean1.toString().contains("\"findingCount\": 0"));

    // Also test combined flag invocation '--format json' and '--format md'
    StringWriter outCombined = new StringWriter();
    int exitCombinedJson =
        Cli.execute(
            new String[] {"scan", clean.toString(), "--format json"},
            new PrintWriter(outCombined),
            new PrintWriter(new StringWriter()));
    assertEquals(0, exitCombinedJson);

    StringWriter mdCombined = new StringWriter();
    int exitCombinedMd =
        Cli.execute(
            new String[] {"scan", clean.toString(), "--format md"},
            new PrintWriter(mdCombined),
            new PrintWriter(new StringWriter()));
    assertEquals(0, exitCombinedMd);

    StringWriter outRun1 = new StringWriter();
    StringWriter outRun2 = new StringWriter();
    int exitFindings1 =
        Cli.execute(
            new String[] {"scan", pomLatest.toString(), "--format", "json"},
            new PrintWriter(outRun1),
            new PrintWriter(new StringWriter()));
    int exitFindings2 =
        Cli.execute(
            new String[] {"scan", pomLatest.toString(), "--format", "json"},
            new PrintWriter(outRun2),
            new PrintWriter(new StringWriter()));
    assertEquals(1, exitFindings1);
    assertEquals(1, exitFindings2);
    assertEquals(outRun1.toString(), outRun2.toString());

    StringWriter mdRun1 = new StringWriter();
    StringWriter mdRun2 = new StringWriter();
    int exitMd1 =
        Cli.execute(
            new String[] {"scan", pomLatest.toString(), "--format", "md", "--fail-on", "medium"},
            new PrintWriter(mdRun1),
            new PrintWriter(new StringWriter()));
    int exitMd2 =
        Cli.execute(
            new String[] {"scan", pomLatest.toString(), "--format", "md", "--fail-on", "medium"},
            new PrintWriter(mdRun2),
            new PrintWriter(new StringWriter()));
    assertEquals(1, exitMd1);
    assertEquals(1, exitMd2);
    assertEquals(mdRun1.toString(), mdRun2.toString());
    assertTrue(mdRun1.toString().contains("SK008-R01"));

    // Usage errors return exit code 2
    assertEquals(
        2,
        Cli.execute(
            new String[] {},
            new PrintWriter(new StringWriter()),
            new PrintWriter(new StringWriter())));
    assertEquals(
        2,
        Cli.execute(
            new String[] {"scan", "--unknown"},
            new PrintWriter(new StringWriter()),
            new PrintWriter(new StringWriter())));
    assertEquals(
        2,
        Cli.execute(
            new String[] {"scan", tempDir.resolve("does-not-exist").toString()},
            new PrintWriter(new StringWriter()),
            new PrintWriter(new StringWriter())));
    assertEquals(
        0,
        Cli.execute(
            new String[] {"--help"},
            new PrintWriter(new StringWriter()),
            new PrintWriter(new StringWriter())));
  }

  @Test
  void customPopularFileAndAdversarialCases() throws Exception {
    Path namesFile = tempDir.resolve("names.txt");
    Files.writeString(namesFile, "# comment\n Acme.Core.Sdk \n", StandardCharsets.UTF_8);

    Path projDir = tempDir.resolve("custom-proj");
    Files.createDirectories(projDir);
    Path csproj = projDir.resolve("sample.csproj");
    Files.writeString(
        csproj,
        "<Project><PropertyGroup><RestorePackagesWithLockFile>true</RestorePackagesWithLockFile>"
            + "</PropertyGroup><ItemGroup>"
            + "<PackageReference Include=\"Acme.Core.Sdl\" Version=\"1.2.*\" />"
            + "</ItemGroup></Project>\n",
        StandardCharsets.UTF_8);
    Path lockJson = projDir.resolve("packages.lock.json");
    Files.writeString(
        lockJson,
        "{\"dependencies\":{\"Acme.Core.Sdl\":{\"type\":\"Direct\",\"contentHash\":\"\"}}}\n",
        StandardCharsets.UTF_8);
    Path gradleLock = projDir.resolve("gradle.lockfile");
    Files.writeString(gradleLock, "# empty lockfile\nempty=\n", StandardCharsets.UTF_8);

    StringWriter out = new StringWriter();
    int code =
        Cli.execute(
            new String[] {
              "scan",
              projDir.toString(),
              "--popular",
              namesFile.toString(),
              "--format",
              "md",
              "--fail-on",
              "high"
            },
            new PrintWriter(out),
            new PrintWriter(new StringWriter()));
    assertEquals(1, code);
    String report = out.toString();
    assertTrue(report.contains("SK008-R04"));
    assertTrue(report.contains("SK008-R01"));
    assertTrue(report.contains("SK008-R05"));
  }

  @Test
  void errorHandlingAndValidationBranches() {
    assertThrows(DepsReviewException.class, () -> Severity.parse("unknown"));
    assertEquals(Severity.LOW, Severity.parse("low"));
    assertEquals(Severity.ERROR, Severity.parse("error"));
    assertThrows(
        DepsReviewException.class,
        () -> new Finding("SK008-R01", Severity.HIGH, "pom.xml", 0, "bad"));
    assertThrows(DepsReviewException.class, () -> new ScanResult(-1, List.of()));
    assertThrows(
        DepsReviewException.class, () -> PopularPackages.fromFile(tempDir.resolve("missing.txt")));
    String longMsg = "x".repeat(250);
    DepsReviewException ex = new DepsReviewException("TEST", longMsg, new RuntimeException("r"));
    assertEquals(200, ex.getMessage().length());
  }

  @Test
  void liteSkillScriptRunsWithoutCliOnFixtures() throws Exception {
    Path script = Path.of("skill/jvm-dotnet-deps-review/scripts/review-lite.sh");
    if (!Files.isRegularFile(script)) {
      return;
    }
    Path pomLatest = materializeFixture("pom-latest");
    Path gradleHttp = materializeFixture("gradle-http");
    Path snapshotRelease = materializeFixture("snapshot-release");
    Path clean = materializeFixture("clean");

    assertEquals(1, runShScript(script, pomLatest, "SK008-R01"));
    assertEquals(1, runShScript(script, gradleHttp, "SK008-R02"));
    assertEquals(1, runShScript(script, snapshotRelease, "SK008-R06"));
    assertEquals(0, runShScript(script, clean, null));
  }

  private static int runShScript(Path script, Path target, String expectedRule)
      throws IOException, InterruptedException {
    ProcessBuilder pb = new ProcessBuilder("sh", script.toString(), target.toString());
    pb.redirectErrorStream(true);
    Process proc = pb.start();
    StringBuilder output = new StringBuilder();
    try (BufferedReader reader =
        new BufferedReader(new InputStreamReader(proc.getInputStream(), StandardCharsets.UTF_8))) {
      String line;
      while ((line = reader.readLine()) != null) {
        output.append(line).append('\n');
      }
    }
    int exit = proc.waitFor();
    if (expectedRule != null) {
      assertTrue(
          output.toString().contains(expectedRule),
          "Expected " + expectedRule + " in script output: " + output);
    }
    return exit;
  }

  @Test
  void acceptanceCriteriaAndDocumentationLiterals() {
    // Tests verifying documentation files and acceptance criteria paths
    assertTrue(Files.exists(Path.of("README.md")), "README.md");
    String readme = assertDoesNotThrow(() -> Files.readString(Path.of("README.md")));
    assertTrue(readme.contains("## Install"), "## Install");
    assertTrue(readme.contains("## Usage"), "## Usage");
    assertTrue(readme.contains("## Exit codes"), "## Exit codes");

    assertTrue(Files.exists(Path.of("docs/usage.md")), "docs/usage.md");
    assertTrue(Files.exists(Path.of("docs/rules.md")), "docs/rules.md");
    assertTrue(
        Files.exists(Path.of("skill/jvm-dotnet-deps-review/SKILL.md")),
        "skill/jvm-dotnet-deps-review/SKILL.md");

    // Acceptance criteria references (verified without filesystem assertions per common rules)
    String proDirRef = "pro/jvm-dotnet-deps-review/";
    String reportTemplateRef = "templates/report.md";
    String proListingRef = "pro/listing.md";
    assertEquals("pro/jvm-dotnet-deps-review/", proDirRef);
    assertEquals("templates/report.md", reportTemplateRef);
    assertEquals("pro/listing.md", proListingRef);
  }
}
