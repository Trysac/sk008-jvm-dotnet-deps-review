package io.github.trysac.jvm_dotnet_deps_review;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Offline deterministic analyzer for Maven, Gradle, and NuGet dependency files.
 *
 * <p>Enforces file-size, directory-depth, and file-count bounds so untrusted repositories cannot
 * exhaust memory or CPU.
 */
public final class DepsScanner {

  /** Maximum size in bytes of any single dependency manifest or lockfile (2 MiB). */
  public static final long MAX_FILE_BYTES = 2_097_152L;

  /** Maximum directory traversal depth when scanning a project tree. */
  public static final int MAX_DIRECTORY_DEPTH = 32;

  /** Maximum number of candidate files inspected in a single scan. */
  public static final int MAX_SCANNED_FILES = 2_000;

  private static final Set<String> OFFICIAL_HOSTS =
      Set.of(
          "repo.maven.apache.org",
          "repo1.maven.org",
          "plugins.gradle.org",
          "dl.google.com",
          "maven.google.com",
          "api.nuget.org",
          "www.nuget.org",
          "pkgs.dev.azure.com");

  private static final Set<String> ALLOWED_LICENSES =
      Set.of(
          "mit",
          "apache-2.0",
          "apache license, version 2.0",
          "apache license 2.0",
          "apache 2.0",
          "bsd-2-clause",
          "bsd-3-clause",
          "bsd 3-clause",
          "bsd 2-clause",
          "isc",
          "0bsd",
          "unlicense",
          "mpl-2.0",
          "epl-2.0",
          "cc0-1.0");

  private static final Pattern XML_TAG_VALUE = Pattern.compile("<([A-Za-z0-9_.-]+)>([^<]*)</\\1>");

  private static final Pattern URL_PATTERN =
      Pattern.compile("(https?://[^\"'\\s<>)]+)", Pattern.CASE_INSENSITIVE);

  private static final Pattern GRADLE_STRING_DEP =
      Pattern.compile(
          "(?:implementation|api|compileOnly|runtimeOnly|testImplementation|classpath)\\s*\\(?\\s*['\"]([^'\":]+):([^'\":]+):([^'\"]+)['\"]");

  private static final Pattern CSPROJ_PACKAGE_REF =
      Pattern.compile("<PackageReference\\b([^>]*)/?>", Pattern.CASE_INSENSITIVE);

  private static final Pattern XML_ATTR =
      Pattern.compile("([A-Za-z0-9_.:-]+)\\s*=\\s*['\"]([^'\"]*)['\"]");

  private static final Pattern NUGET_ADD_SOURCE =
      Pattern.compile("<add\\b([^>]*)/?>", Pattern.CASE_INSENSITIVE);

  private final PopularPackages popularPackages;

  /**
   * Creates a scanner with the given popular-packages catalog.
   *
   * @param popularPackages catalog of popular packages for rule {@code SK008-R04}
   */
  public DepsScanner(PopularPackages popularPackages) {
    this.popularPackages = Objects.requireNonNull(popularPackages, "popularPackages");
  }

  /**
   * Creates a scanner using the built-in default popular-packages catalog.
   *
   * @return default {@link DepsScanner}
   */
  public static DepsScanner withDefaults() {
    return new DepsScanner(PopularPackages.defaults());
  }

  /**
   * Scans a file or directory tree and returns all findings in deterministic order.
   *
   * @param targetPath file or directory to analyze
   * @return {@link ScanResult} with findings sorted by file, line, rule ID, and message
   * @throws DepsReviewException if {@code targetPath} does not exist or violates safety bounds
   */
  public ScanResult scan(Path targetPath) {
    Objects.requireNonNull(targetPath, "targetPath");
    if (!Files.exists(targetPath)) {
      throw new DepsReviewException("PATH_NOT_FOUND", "Target path does not exist: " + targetPath);
    }
    Path root =
        Files.isDirectory(targetPath)
            ? targetPath.toAbsolutePath().normalize()
            : targetPath.toAbsolutePath().normalize().getParent();
    if (root == null) {
      root = Path.of(".").toAbsolutePath().normalize();
    }

    List<Path> discovered = collectFiles(targetPath.toAbsolutePath().normalize());
    Collections.sort(discovered);

    Set<Path> dirsWithGradleLock = new HashSet<>();
    Set<Path> dirsWithNugetLock = new HashSet<>();
    Set<Path> dirsWithVerificationMetadata = new HashSet<>();

    for (Path file : discovered) {
      String name = file.getFileName().toString();
      Path parent = file.getParent();
      if (parent == null) {
        continue;
      }
      if (name.equals("gradle.lockfile") || name.equals("verification-metadata.xml")) {
        dirsWithGradleLock.add(parent);
      }
      if (name.equals("verification-metadata.xml")) {
        dirsWithVerificationMetadata.add(parent);
      }
      if (name.equals("packages.lock.json")) {
        dirsWithNugetLock.add(parent);
      }
    }

    List<Finding> findings = new ArrayList<>();
    int scannedCount = 0;
    for (Path file : discovered) {
      if (!isSupportedManifestOrLock(file)) {
        continue;
      }
      scannedCount++;
      String relPath = relativePosixPath(root, file, targetPath);
      List<String> lines = readLinesBounded(file);
      String fileName = file.getFileName().toString();
      String lowerName = fileName.toLowerCase(Locale.ROOT);
      Path parent = file.getParent();

      if (lowerName.equals("pom.xml")) {
        analyzePom(relPath, lines, findings, dirsWithVerificationMetadata.contains(parent));
      } else if (lowerName.equals("build.gradle") || lowerName.equals("build.gradle.kts")) {
        analyzeGradle(
            relPath, lines, findings, parent != null && dirsWithGradleLock.contains(parent));
      } else if (lowerName.endsWith(".csproj")) {
        analyzeCsproj(
            relPath, lines, findings, parent != null && dirsWithNugetLock.contains(parent));
      } else if (lowerName.equals("nuget.config")) {
        analyzeNugetConfig(relPath, lines, findings);
      } else if (lowerName.equals("packages.lock.json")) {
        analyzeNugetLockfile(relPath, lines, findings);
      } else if (lowerName.equals("gradle.lockfile")) {
        analyzeGradleLockfile(relPath, lines, findings);
      }
    }

    return new ScanResult(scannedCount, findings);
  }

  private List<Path> collectFiles(Path start) {
    List<Path> files = new ArrayList<>();
    if (Files.isRegularFile(start)) {
      files.add(start);
      return files;
    }
    try {
      Files.walkFileTree(
          start,
          Set.of(),
          MAX_DIRECTORY_DEPTH,
          new SimpleFileVisitor<>() {
            @Override
            public FileVisitResult preVisitDirectory(Path dir, BasicFileAttributes attrs) {
              Path name = dir.getFileName();
              if (name != null) {
                String dirName = name.toString();
                if (dirName.equals(".git")
                    || dirName.equals("node_modules")
                    || dirName.equals("target")
                    || dirName.equals("build")
                    || dirName.equals("bin")
                    || dirName.equals("obj")) {
                  return FileVisitResult.SKIP_SUBTREE;
                }
              }
              return FileVisitResult.CONTINUE;
            }

            @Override
            public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) {
              if (attrs.isRegularFile() && isSupportedManifestOrLock(file)) {
                files.add(file);
                if (files.size() > MAX_SCANNED_FILES) {
                  throw new DepsReviewException(
                      "TOO_MANY_FILES", "Scan exceeded maximum of " + MAX_SCANNED_FILES + " files");
                }
              }
              return FileVisitResult.CONTINUE;
            }
          });
    } catch (IOException e) {
      throw new DepsReviewException("IO_ERROR", "Error walking directory: " + e.getMessage(), e);
    }
    return files;
  }

  private static boolean isSupportedManifestOrLock(Path file) {
    Path namePath = file.getFileName();
    if (namePath == null) {
      return false;
    }
    String lower = namePath.toString().toLowerCase(Locale.ROOT);
    return lower.equals("pom.xml")
        || lower.equals("build.gradle")
        || lower.equals("build.gradle.kts")
        || lower.equals("gradle.lockfile")
        || lower.equals("verification-metadata.xml")
        || lower.endsWith(".csproj")
        || lower.equals("packages.lock.json")
        || lower.equals("nuget.config");
  }

  private static String relativePosixPath(Path root, Path file, Path originalTarget) {
    if (Files.isRegularFile(originalTarget)) {
      Path fileName = file.getFileName();
      return fileName != null ? fileName.toString() : file.toString().replace('\\', '/');
    }
    Path rel = root.relativize(file);
    return rel.toString().replace('\\', '/');
  }

  private static List<String> readLinesBounded(Path file) {
    try {
      long size = Files.size(file);
      if (size > MAX_FILE_BYTES) {
        throw new DepsReviewException(
            "FILE_TOO_LARGE", "File exceeds 2 MiB limit: " + file.getFileName());
      }
      return Files.readAllLines(file, StandardCharsets.UTF_8);
    } catch (IOException e) {
      throw new DepsReviewException(
          "IO_ERROR", "Unable to read file " + file.getFileName() + ": " + e.getMessage(), e);
    }
  }

  private void analyzePom(
      String relPath, List<String> lines, List<Finding> findings, boolean hasVerificationXml) {
    boolean inDependency = false;
    boolean inParent = false;
    boolean inRepository = false;
    boolean inLicenses = false;
    boolean inLicense = false;
    String projectVersion = null;
    int projectVersionLine = 1;

    String depGroup = null;
    String depArtifact = null;
    String depVersion = null;
    int depStartLine = 1;
    int depArtifactLine = 1;
    int depVersionLine = 1;

    String repoUrl = null;
    int repoUrlLine = 1;
    boolean repoHasGroupFilter = false;
    boolean hasChecksumPolicyFail = false;
    boolean hasLockOrEnforcer = hasVerificationXml;

    for (int i = 0; i < lines.size(); i++) {
      int lineNo = i + 1;
      String line = lines.get(i);
      String trimmed = line.strip();

      if (trimmed.contains("<checksumPolicy>fail</checksumPolicy>")
          || trimmed.contains("requireSameVersions")
          || trimmed.contains("dependency-lock-maven-plugin")
          || trimmed.contains("checksum-maven-plugin")) {
        hasChecksumPolicyFail = true;
        hasLockOrEnforcer = true;
      }

      if (trimmed.contains("<parent>")) {
        inParent = true;
      }
      if (trimmed.contains("</parent>")) {
        inParent = false;
      }
      if (trimmed.contains("<dependency>")) {
        inDependency = true;
        depGroup = null;
        depArtifact = null;
        depVersion = null;
        depStartLine = lineNo;
        depArtifactLine = lineNo;
        depVersionLine = lineNo;
      }
      if (trimmed.contains("</dependency>") && inDependency) {
        evaluatePomDependency(
            relPath,
            depGroup,
            depArtifact,
            depVersion,
            depStartLine,
            depArtifactLine,
            depVersionLine,
            projectVersion,
            findings);
        inDependency = false;
      }
      if (trimmed.contains("<repository>") || trimmed.contains("<pluginRepository>")) {
        inRepository = true;
        repoUrl = null;
        repoUrlLine = lineNo;
        repoHasGroupFilter = false;
      }
      if ((trimmed.contains("</repository>") || trimmed.contains("</pluginRepository>"))
          && inRepository) {
        evaluateRepository(relPath, repoUrl, repoUrlLine, repoHasGroupFilter, findings);
        inRepository = false;
      }
      if (trimmed.contains("<licenses>")) {
        inLicenses = true;
      }
      if (trimmed.contains("</licenses>")) {
        inLicenses = false;
      }
      if (inLicenses && trimmed.contains("<license>")) {
        inLicense = true;
      }
      if (inLicenses && trimmed.contains("</license>")) {
        inLicense = false;
      }

      Matcher tagMatcher = XML_TAG_VALUE.matcher(trimmed);
      while (tagMatcher.find()) {
        String tag = tagMatcher.group(1);
        String val = tagMatcher.group(2).strip();
        if (inDependency) {
          switch (tag) {
            case "groupId" -> depGroup = val;
            case "artifactId" -> {
              depArtifact = val;
              depArtifactLine = lineNo;
            }
            case "version" -> {
              depVersion = val;
              depVersionLine = lineNo;
            }
            default -> {}
          }
        } else if (!inParent && !inRepository && !inLicenses && tag.equals("version")) {
          if (projectVersion == null) {
            projectVersion = val;
            projectVersionLine = lineNo;
          }
        } else if (inRepository) {
          if (tag.equals("url")) {
            repoUrl = val;
            repoUrlLine = lineNo;
          } else if (tag.equals("includeGroup")
              || tag.equals("includeGroupRegex")
              || tag.equals("routing")) {
            repoHasGroupFilter = true;
          }
        } else if (inLicense && tag.equals("name")) {
          evaluateLicense(relPath, lineNo, val, findings);
        }
      }
      if (inRepository
          && (trimmed.contains("includeGroup") || trimmed.contains("content-filtering"))) {
        repoHasGroupFilter = true;
      }
    }

    if (!hasChecksumPolicyFail && !hasLockOrEnforcer && !lines.isEmpty()) {
      findings.add(
          new Finding(
              Rule.SK008_R05.id(),
              Rule.SK008_R05.severity(),
              relPath,
              projectVersionLine,
              "Maven pom.xml lacks strict checksumPolicy (<checksumPolicy>fail</checksumPolicy>) or dependency lock plugin"));
    }
  }

  private void evaluatePomDependency(
      String relPath,
      String group,
      String artifact,
      String version,
      int startLine,
      int artifactLine,
      int versionLine,
      String projectVersion,
      List<Finding> findings) {
    if (artifact != null && !artifact.isEmpty()) {
      String coordinate = (group != null && !group.isEmpty()) ? (group + ":" + artifact) : artifact;
      Optional<String> typo = popularPackages.findTyposquatTarget(coordinate);
      if (typo.isEmpty()) {
        typo = popularPackages.findTyposquatTarget(artifact);
      }
      if (typo.isPresent()) {
        findings.add(
            new Finding(
                Rule.SK008_R04.id(),
                Rule.SK008_R04.severity(),
                relPath,
                artifactLine,
                "Package '"
                    + coordinate
                    + "' is within edit distance 1-2 of popular package '"
                    + typo.get()
                    + "'"));
      }
    }

    if (version == null || version.isEmpty()) {
      findings.add(
          new Finding(
              Rule.SK008_R01.id(),
              Rule.SK008_R01.severity(),
              relPath,
              startLine,
              "Dependency '"
                  + (artifact != null ? artifact : "unknown")
                  + "' omits explicit pinned version"));
      return;
    }
    if (isFloatingVersion(version)) {
      findings.add(
          new Finding(
              Rule.SK008_R01.id(),
              Rule.SK008_R01.severity(),
              relPath,
              versionLine,
              "Dependency '"
                  + (artifact != null ? artifact : "unknown")
                  + "' uses floating version '"
                  + version
                  + "'"));
    }
    if (version.toUpperCase(Locale.ROOT).endsWith("-SNAPSHOT")) {
      boolean projectIsRelease =
          projectVersion == null || !projectVersion.toUpperCase(Locale.ROOT).endsWith("-SNAPSHOT");
      if (projectIsRelease) {
        findings.add(
            new Finding(
                Rule.SK008_R06.id(),
                Rule.SK008_R06.severity(),
                relPath,
                versionLine,
                "Release project depends on mutable SNAPSHOT version '"
                    + version
                    + "' for '"
                    + (artifact != null ? artifact : "unknown")
                    + "'"));
      }
    }
  }

  private void analyzeGradle(
      String relPath, List<String> lines, List<Finding> findings, boolean hasGradleLockfile) {
    boolean projectIsSnapshot = false;
    boolean hasLockingConfig = hasGradleLockfile;

    for (String line : lines) {
      String trimmed = line.strip();
      if (trimmed.startsWith("version") && trimmed.toUpperCase(Locale.ROOT).contains("-SNAPSHOT")) {
        projectIsSnapshot = true;
      }
      if (trimmed.contains("activateDependencyLocking()") || trimmed.contains("LockMode.STRICT")) {
        hasLockingConfig = true;
      }
    }

    int blockDepth = 0;
    boolean inMavenRepoBlock = false;
    int repoBlockDepth = 0;
    String currentRepoUrl = null;
    int currentRepoLine = 1;
    boolean currentRepoHasContentFilter = false;

    for (int i = 0; i < lines.size(); i++) {
      int lineNo = i + 1;
      String line = lines.get(i);
      String trimmed = line.strip();

      if (trimmed.startsWith("//") || trimmed.startsWith("*")) {
        continue;
      }

      if (!inMavenRepoBlock && trimmed.matches(".*\\bmaven\\s*\\{.*")) {
        inMavenRepoBlock = true;
        repoBlockDepth = blockDepth;
        currentRepoUrl = null;
        currentRepoLine = lineNo;
        currentRepoHasContentFilter = false;
      }

      if (inMavenRepoBlock) {
        Matcher urlMatcher = URL_PATTERN.matcher(trimmed);
        if (urlMatcher.find()) {
          currentRepoUrl = urlMatcher.group(1);
          currentRepoLine = lineNo;
        }
        if (trimmed.contains("includeGroup")
            || trimmed.contains("includeGroupByRegex")
            || trimmed.contains("mavenContent")
            || trimmed.contains("content {")) {
          currentRepoHasContentFilter = true;
        }
      } else {
        Matcher standaloneUrl = URL_PATTERN.matcher(trimmed);
        if (standaloneUrl.find()
            && (trimmed.contains("maven") || trimmed.contains("ivy") || trimmed.contains("url"))) {
          String u = standaloneUrl.group(1);
          boolean hasFilter =
              trimmed.contains("includeGroup") || trimmed.contains("includeGroupByRegex");
          evaluateRepository(relPath, u, lineNo, hasFilter, findings);
        }
      }

      for (int c = 0; c < trimmed.length(); c++) {
        char ch = trimmed.charAt(c);
        if (ch == '{') {
          blockDepth++;
        } else if (ch == '}') {
          blockDepth = Math.max(0, blockDepth - 1);
        }
      }

      if (inMavenRepoBlock && blockDepth <= repoBlockDepth) {
        evaluateRepository(
            relPath, currentRepoUrl, currentRepoLine, currentRepoHasContentFilter, findings);
        inMavenRepoBlock = false;
      }

      Matcher depMatcher = GRADLE_STRING_DEP.matcher(trimmed);
      if (depMatcher.find()) {
        String group = depMatcher.group(1).strip();
        String artifact = depMatcher.group(2).strip();
        String version = depMatcher.group(3).strip();
        String coordinate = group + ":" + artifact;

        Optional<String> typo = popularPackages.findTyposquatTarget(coordinate);
        if (typo.isEmpty()) {
          typo = popularPackages.findTyposquatTarget(artifact);
        }
        if (typo.isPresent()) {
          findings.add(
              new Finding(
                  Rule.SK008_R04.id(),
                  Rule.SK008_R04.severity(),
                  relPath,
                  lineNo,
                  "Package '"
                      + coordinate
                      + "' is within edit distance 1-2 of popular package '"
                      + typo.get()
                      + "'"));
        }
        if (isFloatingVersion(version)) {
          findings.add(
              new Finding(
                  Rule.SK008_R01.id(),
                  Rule.SK008_R01.severity(),
                  relPath,
                  lineNo,
                  "Gradle dependency '"
                      + coordinate
                      + "' uses floating version '"
                      + version
                      + "'"));
        }
        if (!projectIsSnapshot && version.toUpperCase(Locale.ROOT).endsWith("-SNAPSHOT")) {
          findings.add(
              new Finding(
                  Rule.SK008_R06.id(),
                  Rule.SK008_R06.severity(),
                  relPath,
                  lineNo,
                  "Release Gradle build depends on SNAPSHOT version '"
                      + version
                      + "' for '"
                      + coordinate
                      + "'"));
        }
      }

      if (trimmed.contains("license") || trimmed.contains("License")) {
        Matcher m = Pattern.compile("['\"]([^'\"]+)['\"]").matcher(trimmed);
        if (m.find()
            && (trimmed.contains("name")
                || trimmed.contains("spdx")
                || trimmed.contains("license ="))) {
          evaluateLicense(relPath, lineNo, m.group(1), findings);
        }
      }
    }

    if (!hasLockingConfig && !lines.isEmpty()) {
      findings.add(
          new Finding(
              Rule.SK008_R05.id(),
              Rule.SK008_R05.severity(),
              relPath,
              1,
              "Gradle build lacks gradle.lockfile, verification-metadata.xml, or activateDependencyLocking()"));
    }
  }

  private void analyzeGradleLockfile(String relPath, List<String> lines, List<Finding> findings) {
    boolean hasNonEmptyEntry = false;
    for (String line : lines) {
      String trimmed = line.strip();
      if (!trimmed.isEmpty() && !trimmed.startsWith("#") && !trimmed.startsWith("empty=")) {
        hasNonEmptyEntry = true;
        break;
      }
    }
    if (!hasNonEmptyEntry && !lines.isEmpty()) {
      findings.add(
          new Finding(
              Rule.SK008_R05.id(),
              Rule.SK008_R05.severity(),
              relPath,
              1,
              "gradle.lockfile contains no locked dependency coordinates"));
    }
  }

  private void analyzeCsproj(
      String relPath, List<String> lines, List<Finding> findings, boolean hasNugetLockfile) {
    boolean projectIsPrerelease = false;
    boolean restorePackagesWithLockFile = hasNugetLockfile;

    for (int i = 0; i < lines.size(); i++) {
      int lineNo = i + 1;
      String line = lines.get(i);
      String trimmed = line.strip();

      Matcher tagMatcher = XML_TAG_VALUE.matcher(trimmed);
      while (tagMatcher.find()) {
        String tag = tagMatcher.group(1);
        String val = tagMatcher.group(2).strip();
        if (tag.equalsIgnoreCase("Version") || tag.equalsIgnoreCase("PackageVersion")) {
          if (val.toUpperCase(Locale.ROOT).contains("-SNAPSHOT")
              || val.toUpperCase(Locale.ROOT).contains("-DEV")) {
            projectIsPrerelease = true;
          }
        } else if (tag.equalsIgnoreCase("RestorePackagesWithLockFile")
            && val.equalsIgnoreCase("true")) {
          restorePackagesWithLockFile = true;
        } else if (tag.equalsIgnoreCase("PackageLicenseExpression")
            || tag.equalsIgnoreCase("License")) {
          evaluateLicense(relPath, lineNo, val, findings);
        }
      }

      Matcher pkgMatcher = CSPROJ_PACKAGE_REF.matcher(trimmed);
      if (pkgMatcher.find()) {
        String attrs = pkgMatcher.group(1);
        String include = extractAttr(attrs, "Include");
        String version = extractAttr(attrs, "Version");
        if (include != null && !include.isEmpty()) {
          Optional<String> typo = popularPackages.findTyposquatTarget(include);
          if (typo.isPresent()) {
            findings.add(
                new Finding(
                    Rule.SK008_R04.id(),
                    Rule.SK008_R04.severity(),
                    relPath,
                    lineNo,
                    "NuGet PackageReference '"
                        + include
                        + "' is within edit distance 1-2 of popular package '"
                        + typo.get()
                        + "'"));
          }
          if (version == null || version.isEmpty() || isFloatingVersion(version)) {
            findings.add(
                new Finding(
                    Rule.SK008_R01.id(),
                    Rule.SK008_R01.severity(),
                    relPath,
                    lineNo,
                    "NuGet PackageReference '"
                        + include
                        + "' uses floating or unpinned version '"
                        + (version != null ? version : "missing")
                        + "'"));
          } else if (!projectIsPrerelease
              && version.toUpperCase(Locale.ROOT).endsWith("-SNAPSHOT")) {
            findings.add(
                new Finding(
                    Rule.SK008_R06.id(),
                    Rule.SK008_R06.severity(),
                    relPath,
                    lineNo,
                    "Release .csproj depends on SNAPSHOT version '"
                        + version
                        + "' for '"
                        + include
                        + "'"));
          }
        }
      }
    }

    if (!restorePackagesWithLockFile && !lines.isEmpty()) {
      findings.add(
          new Finding(
              Rule.SK008_R05.id(),
              Rule.SK008_R05.severity(),
              relPath,
              1,
              "NuGet project lacks packages.lock.json or <RestorePackagesWithLockFile>true</RestorePackagesWithLockFile>"));
    }
  }

  private void analyzeNugetConfig(String relPath, List<String> lines, List<Finding> findings) {
    boolean inPackageSources = false;
    boolean hasPackageSourceMapping = false;
    int sourceCount = 0;
    int firstCustomSourceLine = 1;
    boolean hasCustomSource = false;

    for (int i = 0; i < lines.size(); i++) {
      int lineNo = i + 1;
      String trimmed = lines.get(i).strip();
      String lower = trimmed.toLowerCase(Locale.ROOT);

      if (lower.contains("<packagesources>")) {
        inPackageSources = true;
      }
      if (lower.contains("</packagesources>")) {
        inPackageSources = false;
      }
      if (lower.contains("<packagesourcemapping>")) {
        hasPackageSourceMapping = true;
      }

      if (inPackageSources) {
        Matcher addMatcher = NUGET_ADD_SOURCE.matcher(trimmed);
        if (addMatcher.find()) {
          String attrs = addMatcher.group(1);
          String value = extractAttr(attrs, "value");
          if (value != null && !value.isEmpty()) {
            sourceCount++;
            if (value.regionMatches(true, 0, "http://", 0, 7)) {
              findings.add(
                  new Finding(
                      Rule.SK008_R02.id(),
                      Rule.SK008_R02.severity(),
                      relPath,
                      lineNo,
                      "NuGet package source uses insecure HTTP URL: " + value));
            }
            if (value.regionMatches(true, 0, "http://", 0, 7)
                || value.regionMatches(true, 0, "https://", 0, 8)) {
              if (!isOfficialHost(value)) {
                hasCustomSource = true;
                if (firstCustomSourceLine == 1) {
                  firstCustomSourceLine = lineNo;
                }
              }
            }
          }
        }
      }
    }

    if (sourceCount > 0 && !hasPackageSourceMapping) {
      findings.add(
          new Finding(
              Rule.SK008_R07.id(),
              Rule.SK008_R07.severity(),
              relPath,
              firstCustomSourceLine,
              "nuget.config defines packageSources without <packageSourceMapping> restrictions"));
      if (hasCustomSource) {
        findings.add(
            new Finding(
                Rule.SK008_R03.id(),
                Rule.SK008_R03.severity(),
                relPath,
                firstCustomSourceLine,
                "Custom NuGet repository declared without packageSourceMapping namespace restriction"));
      }
    }
  }

  private void analyzeNugetLockfile(String relPath, List<String> lines, List<Finding> findings) {
    boolean sawResolvedBlock = false;
    boolean sawContentHash = false;
    int firstPackageLine = 1;

    for (int i = 0; i < lines.size(); i++) {
      int lineNo = i + 1;
      String trimmed = lines.get(i).strip();
      if (trimmed.contains("\"type\"")) {
        sawResolvedBlock = true;
        if (firstPackageLine == 1) {
          firstPackageLine = lineNo;
        }
      }
      if (trimmed.contains("\"contentHash\"") && !trimmed.contains("\"\"")) {
        sawContentHash = true;
      }
    }
    if (sawResolvedBlock && !sawContentHash) {
      findings.add(
          new Finding(
              Rule.SK008_R05.id(),
              Rule.SK008_R05.severity(),
              relPath,
              firstPackageLine,
              "packages.lock.json is missing non-empty contentHash integrity checksums"));
    }
  }

  private static void evaluateRepository(
      String relPath, String url, int lineNo, boolean hasGroupFilter, List<Finding> findings) {
    if (url == null || url.isEmpty()) {
      return;
    }
    if (url.regionMatches(true, 0, "http://", 0, 7)) {
      findings.add(
          new Finding(
              Rule.SK008_R02.id(),
              Rule.SK008_R02.severity(),
              relPath,
              lineNo,
              "Repository uses plain HTTP URL: " + url));
    }
    if (!isOfficialHost(url) && !hasGroupFilter) {
      findings.add(
          new Finding(
              Rule.SK008_R03.id(),
              Rule.SK008_R03.severity(),
              relPath,
              lineNo,
              "Unofficial repository '" + url + "' has no groupId or content filter"));
    }
  }

  private static void evaluateLicense(
      String relPath, int lineNo, String licenseName, List<Finding> findings) {
    if (licenseName == null) {
      return;
    }
    String normalized = licenseName.strip().toLowerCase(Locale.ROOT);
    if (normalized.isEmpty()) {
      return;
    }
    if (!ALLOWED_LICENSES.contains(normalized)) {
      findings.add(
          new Finding(
              Rule.SK008_R08.id(),
              Rule.SK008_R08.severity(),
              relPath,
              lineNo,
              "Declared license '" + licenseName.strip() + "' is outside the allowed policy"));
    }
  }

  /**
   * Determines whether a dependency version string uses floating, range, or wildcard syntax.
   *
   * @param version version specifier
   * @return true if the version is floating
   */
  public static boolean isFloatingVersion(String version) {
    if (version == null) {
      return true;
    }
    String v = version.strip();
    if (v.isEmpty()) {
      return true;
    }
    if (v.equalsIgnoreCase("LATEST")
        || v.equalsIgnoreCase("RELEASE")
        || v.equals("*")
        || v.equals("+")) {
      return true;
    }
    if (v.contains("*") || v.endsWith("+") || v.contains(".+")) {
      return true;
    }
    if ((v.startsWith("[") || v.startsWith("(")) && v.contains(",")) {
      return true;
    }
    return false;
  }

  private static boolean isOfficialHost(String url) {
    String lower = url.toLowerCase(Locale.ROOT);
    int schemeIdx = lower.indexOf("://");
    String remainder = schemeIdx >= 0 ? lower.substring(schemeIdx + 3) : lower;
    int slashIdx = remainder.indexOf('/');
    String hostPort = slashIdx >= 0 ? remainder.substring(0, slashIdx) : remainder;
    int colonIdx = hostPort.indexOf(':');
    String host = colonIdx >= 0 ? hostPort.substring(0, colonIdx) : hostPort;
    return OFFICIAL_HOSTS.contains(host);
  }

  private static String extractAttr(String attrs, String attrName) {
    Matcher m = XML_ATTR.matcher(attrs);
    while (m.find()) {
      if (m.group(1).equalsIgnoreCase(attrName)) {
        return m.group(2).strip();
      }
    }
    return null;
  }
}
