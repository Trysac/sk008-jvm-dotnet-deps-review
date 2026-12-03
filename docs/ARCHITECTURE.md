# Architecture

The project is composed of five core components:

- **`Cli`**: Entry point parsing arguments and managing exit codes via standard I/O streams.
- **`DepsScanner`**: Offline deterministic analyzer implementing recursive directory walks with safety bounds (2 MiB per file, 32 depth limit).
- **`PopularPackages`**: Catalog of JVM/NuGet dependencies and Levenshtein edit distance logic for typosquatting (`SK008-R04`).
- **`ReportFormatter`**: Serializer for deterministic JSON and Markdown output.
- **`Finding`/`Rule`**: Value objects holding scan results, sorted by file path, line number, rule ID, and message.