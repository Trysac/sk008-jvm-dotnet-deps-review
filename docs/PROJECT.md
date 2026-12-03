# Project record

## Objective

Review Maven, Gradle and NuGet dependency files offline: floating versions, untrusted or HTTP repositories, typosquatting-like names, missing checksums, license hints. Produces a risk report.

## Scope

- Analysis of `pom.xml`, `build.gradle`, `build.gradle.kts`, `gradle.lockfile`, `*.csproj`, `packages.lock.json`, and `nuget.config`.
- Rules `SK008-R01` through `SK008-R08`.
- Public API for library usage.

## Out-of-scope

- Transitive dependency tree resolution.
- CVE vulnerability database lookups.
- Android-specific or Kotlin Multiplatform-specific logic.

## Effort metrics

| Metric | Value |
|---|---|
| Tokens (input / output) | 1445342 / 95410 |
| Hours (human) | pending measurement |
| Cost (USD) | 2.2958 |

## Factory run sk008 (measured from API usage)

| Date (UTC) | Phase | Model | Batch | Input | Output | Cache write | Cache read | Cost (USD) |
|---|---|---|---|---|---|---|---|---|
| 2026-12-03 | generation | google/gemini-4-argon | yes | 8415 | 27256 | 0 | 0 | 0.5788 |
| 2026-12-03 | generation | google/gemini-4-argon | yes | 8415 | 26750 | 0 | 0 | 0.5687 |
| 2026-12-03 | generation | google/gemini-4-argon | yes | 8620 | 37172 | 0 | 0 | 0.7779 |
| 2026-12-03 | fix-1 | google/gemini-3.8-flash | no | 220342 | 1837 | 0 | 383542 | 0.2009 |
| 2026-12-03 | audit | google/gemini-3.8-flash | no | 146328 | 782 | 0 | 645784 | 0.1611 |
| 2026-12-03 | docs | google/gemini-3.1-flash-lite | no | 23896 | 1613 | 0 | 0 | 0.0084 |

Total: $2.2958. Prices: vertex line, as measured by its adapter. Providers serve the current version of each model id, so the date tells which version answered; versions, launch stages and price sources per line are in the factory's model register (docs/MODELS.md).
