# Rules Reference

## SK008-R01
- **What**: Floating or unpinned dependency version (`LATEST`, `RELEASE`, `1.+`, `*`, `+`, or version ranges `[1.0,2.0)`).
- **Why**: Floating versions break build reproducibility and silently pull untrusted upstream updates.
- **Fix**: Pin an exact immutable version string.
- **Heuristic caveat**: Version properties (`${guava.version}`) are not resolved across parent POMs offline.

## SK008-R02
- **What**: Repository or package source configured over plain `http://`.
- **Why**: Plain HTTP exposes artifact downloads to man-in-the-middle tampering.
- **Fix**: Switch the repository URL to `https://`.
- **Heuristic caveat**: Only inspects URLs declared directly in the manifest or `nuget.config`.

## SK008-R03
- **What**: Non-official repository declared without group or namespace filtering.
- **Why**: Dependency confusion attacks exploit unscoped secondary feeds.
- **Fix**: Restrict the repository with `<includeGroup>`, Gradle `content { includeGroup ... }`, or NuGet `<packageSourceMapping>`.
- **Heuristic caveat**: Recognizes Maven Central, Gradle Plugin Portal, Google Maven, and nuget.org as official hosts.

## SK008-R04
- **What**: Package name within Levenshtein edit distance 1 or 2 of a known popular package.
- **Why**: Attackers register near-miss names (such as `Newtonsoft.Jsn`) to harvest credentials during build restore.
- **Fix**: Verify the spelling against the official package coordinate or add legitimate internal names to `--popular`.
- **Heuristic caveat**: Short names under 4 characters are skipped to avoid false positives.

## SK008-R05
- **What**: Missing lockfile or checksum verification.
- **Why**: Without lockfiles or strict checksum policies, transitive updates or tampered cache entries go undetected.
- **Fix**: Enable `<checksumPolicy>fail</checksumPolicy>`, `gradle.lockfile` (`activateDependencyLocking()`), or `packages.lock.json` (`<RestorePackagesWithLockFile>true</RestorePackagesWithLockFile>`).
- **Heuristic caveat**: Checks file presence and manifest flags in the same module directory.

## SK008-R06
- **What**: `-SNAPSHOT` dependency declared inside a release manifest.
- **Why**: Release artifacts must never depend on mutable snapshot coordinates.
- **Fix**: Replace `-SNAPSHOT` versions with released versions before cutting a release.
- **Heuristic caveat**: If the project itself has a `-SNAPSHOT` version, snapshot dependencies are allowed.

## SK008-R07
- **What**: `nuget.config` declares `<packageSources>` without `<packageSourceMapping>`.
- **Why**: Without source mapping, NuGet queries every configured feed for every package ID.
- **Fix**: Add a `<packageSourceMapping>` section mapping package prefixes to specific sources.
- **Heuristic caveat**: Evaluated per `nuget.config` file without merging machine-wide configurations.

## SK008-R08
- **What**: Declared project or package license is outside the allowed permissive policy.
- **Why**: Copyleft or proprietary licenses (for example `GPL-3.0-only`) may conflict with distribution policies.
- **Fix**: Use an approved SPDX identifier (`MIT`, `Apache-2.0`, `BSD-2-Clause`, `BSD-3-Clause`, `ISC`, `MPL-2.0`, `EPL-2.0`).
- **Heuristic caveat**: Inspects declared license metadata in manifests, not transitive third-party JAR headers.
