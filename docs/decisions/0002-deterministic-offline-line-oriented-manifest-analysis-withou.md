# Deterministic Offline Line-Oriented Manifest Analysis Without External Parsers

Status: accepted (generated, pending human review)

## Context

The tool must inspect Maven XML, Gradle Groovy/Kotlin DSL, and NuGet XML/JSON dependency manifests and lockfiles offline in Java 21 with zero external runtime dependencies, preserving exact 1-based line numbers for every finding and guaranteeing byte-identical output across runs.

## Decision

Implement a bounded, line-oriented scanner (`DepsScanner`) in the standard library that tracks manifest sections, line numbers, lockfile presence, and Levenshtein edit distances against a versioned popular-packages catalog, paired with POSIX `sh`/`awk` scripts for the Lite and Pro agent skills.

## Consequences

Every finding reports its exact 1-based source line, execution requires no network or third-party dependencies, resource consumption is strictly bounded by file-size and directory-depth limits, and output is deterministic across platforms.
