[![Release](https://jitpack.io/v/umjammer/vavi-idea-plugin-maven.svg)](https://jitpack.io/#umjammer/vavi-idea-plugin-maven)
[![Java CI](https://github.com/umjammer/vavi-idea-plugin-maven/actions/workflows/maven.yml/badge.svg)](https://github.com/umjammer/vavi-idea-plugin-maven/actions/workflows/maven.yml)
[![CodeQL](https://github.com/umjammer/vavi-idea-plugin-maven/actions/workflows/codeql.yml/badge.svg)](https://github.com/umjammer/vavi-idea-plugin-maven/actions/workflows/codeql.yml)
![Java](https://img.shields.io/badge/Java-25-b07219)

# vavi-idea-plugin-maven

<img alt="logo" src="src/test/resources/duke_idea_plugin_maven.png" width="160" />

## Install

 * [maven](https://jitpack.io/#umjammer/vavi-idea-plugin-maven)

## Usage

 * put the caret on a `<version>` tag of a dependency / plugin / parent in `pom.xml` and press `cmd+/` (`ctrl+/`):
   the latest version list is fetched from the repository (Maven Central `maven-metadata.xml`, no database nor scraping) and shown as a popup.
   Elsewhere `cmd+/` works as usual (comment).
 * versions which have newer releases are highlighted (weak warning, quick fix: update). Inspection: `Maven > Newer dependency version available`.
   Versions of all poms are prefetched in the background when a project is opened. Cache TTL is 30 minutes.
 * a stable version is compared with stable releases only. Ranges are skipped.
 * a version given by a property reference (`<version>${foo.version}</version>`) is highlighted on the property definition
   (`<foo.version>1.0</foo.version>`) in the same pom, the quick fix updates it there. A property shared by several artifacts
   gets one warning listing them. Composite references (e.g. `${a}-${b}`) and properties of other poms (parent) are skipped.
 * wrong versions (e.g. ones deleted on jitpack but still in its metadata, byte-buddy `*-jdk5`) are never suggested when they are
   listed in an exclusion properties file: the bundled [`vavi-maven-exclusion.properties`](src/main/resources/META-INF/vavi-maven-exclusion.properties)
   and your own `~/.config/vavi-idea-plugin-maven/exclusion.properties` (or the system property `vavi.idea.plugin.maven.exclusion`), merged.
   ```properties
   # key: groupId:artifactId (escape ':' as '\:'), artifactId may be '*' for the whole group
   # value: comma separated version globs ('*', '?')
   com.github.umjammer\:mp3spi = 1.19.5, 1.19.15
   net.bytebuddy\:* = *-jdk5
   ```
 * a dependency which brings vulnerable transitive dependencies is highlighted on its `<artifactId>` (warning, also shown in the
   "Vulnerability found in dependency" popup). Quick fix "Replace vulnerable transitive dependencies with updated versions":
   adds `<exclusions>` for them and adds their newest stable versions as direct dependencies (same scope) just after it.
   When a vulnerable one has no newer version, its renamed artifact in the same group (`*-<artifactId>`, e.g. jetty 12
   `jetty-websocket-core-common` for jetty 11 `websocket-core-common`, found by Maven Central search) is added instead.
   Inspection: `Maven > Vulnerable transitive dependencies`. The dependency tree comes from the IDE maven support (needs the Maven plugin),
   vulnerabilities from [OSV](https://osv.dev) and from the bundled package checker (Mend.io) results if it is enabled,
   so a dependency marked by the package checker gets the quick fix too.

## References

- [jb neglect 4y](https://youtrack.jetbrains.com/issue/IDEA-149572/Maven-repository-index-does-not-update)

## TODO

- find dead jar then exclude
  - https://github.com/parttimenerd/dead-code-agent
  - https://github.com/ASSERT-KTH/depclean
  - Maven Dependency Plugin (dependency:analyze)
  - https://github.com/DanielLiu1123/jarinker
  - ProGuard
  - Maven Shade Plugin (minimizeJar)
  - jdeps

---

<sub>image designed by @umjammer, drawn by nano banana</sub>
