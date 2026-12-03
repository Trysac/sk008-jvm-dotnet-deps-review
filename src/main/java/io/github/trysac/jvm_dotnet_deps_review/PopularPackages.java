package io.github.trysac.jvm_dotnet_deps_review;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * Built-in and user-supplied catalog of popular Maven, Gradle, and NuGet packages used for
 * typosquatting detection ({@code SK008-R04}).
 */
public final class PopularPackages {

  /** Maximum file size in bytes for a custom popular-packages list (1 MiB). */
  public static final long MAX_LIST_BYTES = 1_048_576L;

  /** Maximum number of entries retained in the popular-packages set. */
  public static final int MAX_ENTRIES = 10_000;

  private static final List<String> DEFAULT_PACKAGES =
      List.of(
          // JVM (groupId:artifactId and artifactId forms)
          "com.google.guava:guava",
          "guava",
          "org.apache.commons:commons-lang3",
          "commons-lang3",
          "com.fasterxml.jackson.core:jackson-databind",
          "jackson-databind",
          "com.fasterxml.jackson.core:jackson-core",
          "jackson-core",
          "org.slf4j:slf4j-api",
          "slf4j-api",
          "ch.qos.logback:logback-classic",
          "logback-classic",
          "org.springframework.boot:spring-boot-starter-web",
          "spring-boot-starter-web",
          "org.springframework.boot:spring-boot-starter",
          "spring-boot-starter",
          "org.junit.jupiter:junit-jupiter",
          "junit-jupiter",
          "org.mockito:mockito-core",
          "mockito-core",
          "org.projectlombok:lombok",
          "lombok",
          "com.squareup.okhttp3:okhttp",
          "okhttp",
          "org.apache.httpcomponents.client5:httpclient5",
          "httpclient5",
          "org.postgresql:postgresql",
          "postgresql",
          // NuGet
          "Newtonsoft.Json",
          "Serilog",
          "AutoMapper",
          "Dapper",
          "FluentValidation",
          "MediatR",
          "Polly",
          "NUnit",
          "xunit",
          "Moq",
          "StackExchange.Redis",
          "Microsoft.Extensions.Logging",
          "Microsoft.Extensions.DependencyInjection",
          "Microsoft.EntityFrameworkCore",
          "Npgsql",
          "RestSharp",
          "Bogus",
          "Swashbuckle.AspNetCore");

  private final List<String> canonicalNames;
  private final Set<String> exactLowerNames;

  private PopularPackages(List<String> names) {
    Set<String> lower = new LinkedHashSet<>();
    List<String> canonical = new ArrayList<>();
    for (String raw : names) {
      if (raw == null) {
        continue;
      }
      String trimmed = raw.strip();
      if (trimmed.isEmpty() || trimmed.startsWith("#")) {
        continue;
      }
      if (trimmed.length() > Text.MAX_TOKEN_LENGTH) {
        throw new DepsReviewException(
            "INPUT_TOO_LARGE", "Popular package name exceeds maximum length");
      }
      String key = trimmed.toLowerCase(Locale.ROOT);
      if (lower.add(key)) {
        canonical.add(trimmed);
        if (canonical.size() >= MAX_ENTRIES) {
          break;
        }
      }
    }
    this.canonicalNames = Collections.unmodifiableList(canonical);
    this.exactLowerNames = Collections.unmodifiableSet(lower);
  }

  /**
   * Returns the built-in versioned list of popular JVM and .NET packages.
   *
   * @return default {@link PopularPackages}
   */
  public static PopularPackages defaults() {
    return new PopularPackages(DEFAULT_PACKAGES);
  }

  /**
   * Loads a custom list of popular package names from a UTF-8 file (one package per line), combined
   * with the built-in defaults.
   *
   * @param path file containing package names
   * @return loaded {@link PopularPackages}
   * @throws DepsReviewException if the file cannot be read or exceeds {@link #MAX_LIST_BYTES}
   */
  public static PopularPackages fromFile(Path path) {
    Objects.requireNonNull(path, "path");
    if (!Files.isRegularFile(path)) {
      throw new DepsReviewException("POPULAR_FILE_NOT_FOUND", "Popular file not found: " + path);
    }
    try {
      long size = Files.size(path);
      if (size > MAX_LIST_BYTES) {
        throw new DepsReviewException(
            "INPUT_TOO_LARGE", "Popular packages file exceeds 1 MiB limit");
      }
      List<String> lines = Files.readAllLines(path, StandardCharsets.UTF_8);
      List<String> merged = new ArrayList<>(DEFAULT_PACKAGES.size() + lines.size());
      merged.addAll(lines);
      merged.addAll(DEFAULT_PACKAGES);
      return new PopularPackages(merged);
    } catch (IOException e) {
      throw new DepsReviewException(
          "IO_ERROR", "Failed to read popular packages file: " + e.getMessage(), e);
    }
  }

  /**
   * Returns the canonical list of known popular package names.
   *
   * @return unmodifiable list of package names
   */
  public List<String> canonicalNames() {
    return canonicalNames;
  }

  /**
   * Checks whether {@code candidate} is within Levenshtein edit distance 1 or 2 of a known popular
   * package (and is not itself an exact match in the catalog).
   *
   * @param candidate package coordinate or name to test
   * @return closest popular package name when edit distance is 1 or 2, otherwise empty
   */
  public Optional<String> findTyposquatTarget(String candidate) {
    Objects.requireNonNull(candidate, "candidate");
    String trimmed = candidate.strip();
    if (trimmed.length() < 4 || trimmed.length() > Text.MAX_TOKEN_LENGTH) {
      return Optional.empty();
    }
    String lower = trimmed.toLowerCase(Locale.ROOT);
    if (exactLowerNames.contains(lower)) {
      return Optional.empty();
    }
    // Also check if groupId:artifactId has an exact artifactId match
    int colon = lower.indexOf(':');
    if (colon >= 0 && colon + 1 < lower.length()) {
      String artifactPart = lower.substring(colon + 1);
      if (exactLowerNames.contains(artifactPart)) {
        return Optional.empty();
      }
    }
    String bestMatch = null;
    int bestDistance = Integer.MAX_VALUE;
    for (String popular : canonicalNames) {
      boolean popularHasColon = popular.indexOf(':') >= 0;
      boolean candidateHasColon = colon >= 0;
      if (popularHasColon != candidateHasColon) {
        continue;
      }
      if (Math.abs(popular.length() - trimmed.length()) > 2) {
        continue;
      }
      int distance = Text.editDistance(trimmed, popular);
      if (distance >= 1 && distance <= 2 && distance < bestDistance) {
        bestDistance = distance;
        bestMatch = popular;
        if (distance == 1) {
          break;
        }
      }
    }
    return Optional.ofNullable(bestMatch);
  }
}
