package io.github.trysac.jvm_dotnet_deps_review;

/** Rule catalog for {@code jvm-dotnet-deps-review}. */
public enum Rule {
  /** SK008-R01: Floating version (`LATEST`, `RELEASE`, `1.+`, `*`). */
  SK008_R01("SK008-R01", Severity.HIGH, "Floating dependency version"),
  /** SK008-R02: Plain HTTP repository URL. */
  SK008_R02("SK008-R02", Severity.HIGH, "Insecure HTTP repository"),
  /** SK008-R03: Unofficial repository without group or content restriction. */
  SK008_R03("SK008-R03", Severity.MEDIUM, "Unofficial repository without group restriction"),
  /** SK008-R04: Package name within edit distance 1-2 of a popular package. */
  SK008_R04("SK008-R04", Severity.HIGH, "Potential typosquatting package name"),
  /** SK008-R05: Missing lockfile or checksum verification. */
  SK008_R05("SK008-R05", Severity.MEDIUM, "Missing lockfile or checksum verification"),
  /** SK008-R06: SNAPSHOT dependency used inside a release project. */
  SK008_R06("SK008-R06", Severity.HIGH, "SNAPSHOT dependency in release build"),
  /** SK008-R07: NuGet configuration without packageSourceMapping. */
  SK008_R07("SK008-R07", Severity.MEDIUM, "NuGet sources without packageSourceMapping"),
  /** SK008-R08: Declared license outside the allowed policy. */
  SK008_R08("SK008-R08", Severity.MEDIUM, "Declared license outside allowed policy");

  private final String id;
  private final Severity severity;
  private final String title;

  Rule(String id, Severity severity, String title) {
    this.id = id;
    this.severity = severity;
    this.title = title;
  }

  /**
   * Returns the stable rule identifier (for example {@code SK008-R01}).
   *
   * @return rule identifier
   */
  public String id() {
    return id;
  }

  /**
   * Returns the default severity of this rule.
   *
   * @return severity
   */
  public Severity severity() {
    return severity;
  }

  /**
   * Returns the short human-readable title of this rule.
   *
   * @return rule title
   */
  public String title() {
    return title;
  }
}
