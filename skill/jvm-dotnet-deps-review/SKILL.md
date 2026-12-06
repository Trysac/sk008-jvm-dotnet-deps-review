---
name: jvm-dotnet-deps-review
description: "Review Maven, Gradle and NuGet dependency files offline: floating versions, untrusted or HTTP repositories, typosquatting-like names, missing checksums, license hints. Produces a risk report."
metadata:
  version: "1.0.0"
---

# jvm-dotnet-deps-review (Lite)

Offline auditing skill for Maven (`pom.xml`) and Gradle (`build.gradle`, `build.gradle.kts`) dependency files. Checks for floating versions (`SK008-R01`), plain HTTP repositories (`SK008-R02`), and mutable `SNAPSHOT` dependencies inside release manifests (`SK008-R06`) using POSIX `sh` and `awk` without network access or building any binary.

## When to use

- "Review the dependencies in my pom.xml"
- "Are there floating versions in Gradle?"
- "Check our JVM manifests for HTTP repositories or SNAPSHOT versions before release"

## When NOT to use

- Go modules: use go-deps-review, which reads go.mod and go.sum.
- Known vulnerabilities in resolved versions: the review is offline and has no CVE data; run OWASP Dependency-Check, `dotnet list package --vulnerable` or a similar scanner.
- Transitive dependencies that only appear after resolution: it reads the declared files, not the resolved dependency tree or lockfile graph.
- Planning a framework upgrade such as Spring Boot 2 to 3 or .NET Framework to .NET 8: use spring-boot-2to3-migration or dotnet-framework-to-net8-migration.
- Confirming that a package name is real rather than invented by an assistant: use hallucinated-dependency-check.

## Agent flow

1. Detect build manifests (`pom.xml`, `build.gradle`, `build.gradle.kts`) in the target directory.
2. Run the offline Lite script `scripts/review-lite.sh <path>`.
3. Inspect reported findings (`file:line: RULE message`) for floating versions (`SK008-R01`), HTTP repositories (`SK008-R02`), and `SNAPSHOT` artifacts in release builds (`SK008-R06`).
4. Consult `references/checklist-lite.md` for remediation guidance.
5. Present a concise risk summary ordered by file and line number.

## Running the scripts

```sh
sh skill/jvm-dotnet-deps-review/scripts/review-lite.sh <path>
```

Exit codes:
- `0`: No findings.
- `1`: One or more findings reported.
- `2`: Usage error or missing target path.
