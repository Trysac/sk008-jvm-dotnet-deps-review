# Security & Threat Model

## Threat Model

Analysis of untrusted dependency manifests (`pom.xml`, `build.gradle`, `*.csproj`, `nuget.config`, lockfiles). The scanner treats all input as potentially malicious.

## Defensive Controls

- **Isolation**: Zero network, zero external execution, zero environment variable reads.
- **Input Caps**:
  - Max file size: 2 MiB (`DepsScanner.MAX_FILE_BYTES`).
  - Max directory depth: 32 (`DepsScanner.MAX_DIRECTORY_DEPTH`).
  - Max files scanned: 2,000 (`DepsScanner.MAX_SCANNED_FILES`).
  - Max popular package entries: 10,000.
  - Max token length: 512 characters (`Text.MAX_TOKEN_LENGTH`).
- **Robustness**: Exception handling ensures that invalid or large input files result in clear error reporting rather than resource exhaustion.