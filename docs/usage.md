# CLI and Library Usage

## Command Syntax

```sh
jvm-dotnet-deps-review scan <path> [--format json|md] [--popular <file>] [--fail-on low|medium|high|error]
```

## Flags

| Flag | Default | Description |
| --- | --- | --- |
| `<path>` | *(required)* | File or directory tree to scan offline |
| `--format json\|md` | `md` | Output report format (`json` or `md`) |
| `--popular <file>` | built-in list | Path to a UTF-8 file with additional popular package names (one per line) |
| `--fail-on <severity>` | `low` | Minimum severity (`low`, `medium`, `high`, `error`) that causes exit code `1` |
| `--help`, `-h` | — | Print usage synopsis and exit `0` |

## Supported Input Files

- Maven: `pom.xml`, `verification-metadata.xml`
- Gradle: `build.gradle`, `build.gradle.kts`, `gradle.lockfile`
- NuGet: `*.csproj`, `packages.lock.json`, `nuget.config`

## Exit Codes

- `0`: Scan succeeded with no findings at or above `--fail-on`.
- `1`: Scan succeeded and detected findings at or above `--fail-on`.
- `2`: Invalid CLI arguments, missing path, or file exceeding safety limits.
