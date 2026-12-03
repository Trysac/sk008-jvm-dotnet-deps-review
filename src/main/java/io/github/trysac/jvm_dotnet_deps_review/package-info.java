/**
 * Offline dependency review tool and library for Maven, Gradle, and NuGet manifests.
 *
 * <p>Provides deterministic inspection of {@code pom.xml}, {@code build.gradle}, {@code
 * build.gradle.kts}, {@code gradle.lockfile}, {@code *.csproj}, {@code packages.lock.json}, and
 * {@code nuget.config} files for floating versions, insecure HTTP repositories, unscoped third
 * party repositories, typosquatting candidates, missing lockfiles or checksums, SNAPSHOT
 * dependencies in release manifests, missing NuGet packageSourceMapping, and disallowed licenses.
 */
package io.github.trysac.jvm_dotnet_deps_review;
