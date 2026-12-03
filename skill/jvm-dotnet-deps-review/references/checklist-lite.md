# Lite Dependency Audit Checklist (Maven and Gradle)

## SK008-R01 — Floating dependency version
- **What**: Versions declared as `LATEST`, `RELEASE`, `*`, `+`, `1.+`, or open ranges `[1.0,2.0)`.
- **Risk**: Builds are non-reproducible and automatically pull unreviewed upstream releases.
- **Fix**: Pin exact semantic versions (for example `33.0.0-jre`).

## SK008-R02 — Repository over plain HTTP
- **What**: Maven or Gradle repository URLs starting with `http://`.
- **Risk**: Man-in-the-middle tampering during artifact downloads.
- **Fix**: Replace `http://` with `https://`.

## SK008-R06 — SNAPSHOT dependency in release build
- **What**: A release project (whose own version does not end in `-SNAPSHOT`) depending on a `-SNAPSHOT` artifact.
- **Risk**: Mutable artifacts break release reproducibility.
- **Fix**: Replace `-SNAPSHOT` coordinates with an immutable release version.
