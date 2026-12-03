# jvm-dotnet-deps-review

Review Maven, Gradle and NuGet dependency files offline: floating versions, untrusted or HTTP repositories, typosquatting-like names, missing checksums, license hints. Produces a risk report.

## Install

Build with Maven and Java 21:

```sh
mvn clean install
```

## Usage

CLI Example:

```sh
java -cp target/jvm-dotnet-deps-review.jar io.github.trysac.jvm_dotnet_deps_review.Cli scan ./my-project --format md --fail-on medium
```

Java Library Example:

```java
import io.github.trysac.jvm_dotnet_deps_review.DepsScanner;
import io.github.trysac.jvm_dotnet_deps_review.ReportFormatter;
import io.github.trysac.jvm_dotnet_deps_review.ScanOptions;
import io.github.trysac.jvm_dotnet_deps_review.ScanResult;
import java.nio.file.Path;

ScanResult result = DepsScanner.withDefaults().scan(Path.of("./project"));
String report = ReportFormatter.format(result, ScanOptions.OutputFormat.JSON);
System.out.println(report);
```

## Why not supply-chain-risk-auditor?

Existing tools like the Trail of Bits `supply-chain-risk-auditor` do not support the JVM/NuGet ecosystem requirements and lack the specific offline, deterministic rule set required for our auditing environment.

## Exit codes

- `0`: No findings detected at or above the threshold.
- `1`: One or more findings met or exceeded the threshold.
- `2`: Usage error, missing inputs, or invalid flags.

See [docs/SECURITY.md](docs/SECURITY.md) for safety limits.