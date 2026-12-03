# Testing

## Policy

- Every rule implemented in `Rule.java` is covered by at least one positive (violation) and one negative (clean) fixture.
- Property-based tests via `jqwik` verify string normalization and edit distance bounds.
- Deterministic verification: The scanner does not depend on environment state or wall-clock time.

## Test Files

- `DepsScannerTest.java`: Integration tests using `src/test/resources/fixtures/` to verify rule reporting.
- `CliTest.java`: Verified exit codes (`0`, `1`, `2`) based on command-line arguments.
- `PopularPackagesTest.java`: Typosquatting accuracy against built-in lists.
- `ReportFormatterTest.java`: Ensures byte-identical output for Markdown and JSON reports.