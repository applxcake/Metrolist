# Desktop reflection and Mandarin size reduction

Both changes are implemented without a version change. All changes are left
uncommitted. Measurements use this worktree's Linux x86-64 release distributable,
with the same ProGuard configuration apart from the audited reflection warnings
and removal of the pinyin keep/warning rules. No AppImage size delta is claimed.

## Measured release JAR size

| Measurement | Before | After | Reduction |
| --- | ---: | ---: | ---: |
| Total distributable JAR bytes | 91,372,109 | 85,464,750 | **5,907,359** |
| JAR count | 163 | 158 | 5 |

The reduction is **5.91 MB / 5.63 MiB** (6.47% of JAR bytes).
Removed release JARs: kotlin-reflect 3,496,093 bytes, pinyin 695,582 bytes,
nlp-common 1,954,228 bytes, heaven 20,187 bytes, and its now-unused
apiguardian-api dependency 404 bytes. The shared desktop JAR grows 259,135 bytes
for the implementation, table, and attribution. Every other release JAR has
the same size. JSON inventories are `build/desktop-slim/before-jars.json` and
`after-jars.json`. These are actual ProGuard/jpackage outputs, not Maven cache
artifact sizes, and must not be subtracted directly from the 136.5 MB AppImage.

The table is **264,352 bytes uncompressed**, or 278,361 bytes including licenses
and notice. Its compressed JAR entry is 246,743 bytes. See
[desktop-mandarin.md](desktop-mandarin.md) for data sources, licensing, format,
regeneration, and compatibility choices.

## Implementation

Desktop configurations in both `shared` and `desktopApp` exclude kotlin-reflect,
including the runtime consumed by ProGuard and jpackage. The existing
`testServerWithoutReflection` task now uses the real desktop test classpath,
without filtering a dependency away just for the test. Ordinary `desktopTest`
also enables the existing assertion that ReflectionFactoryImpl cannot load and
forces Ktor development mode on externally to test the server's explicit override.

`LocalDeviceServer` remains the sole embedded-server creation site. It uses direct
modules, disables development mode and watched paths, and handles WebSocket
text with explicit protocol serialization. The four suppressed optional Ktor
reflection helper classes are the same ones audited in
[android-kotlin-reflect.md](android-kotlin-reflect.md). Enabling named modules,
reflective receive/serialization, reload, or upgrading Ktor requires revalidation.

The release integrity task rejects kotlin-reflect JARs, repackaged
ReflectionFactoryImpl, and the removed pinyin/nlp-common/heaven JARs, and requires
the generated Mandarin resource.

## Validation and exact commands

All Gradle invocations were sequential from this worker. Common build flags:
`--max-workers=2 -Pkotlin.compiler.execution.strategy=in-process --no-configuration-cache`.

1. Baseline `./gradlew :desktopApp:createReleaseDistributable`: **passed**;
   inventory saved before changes.
2. Before replacement, `./gradlew :shared:desktopTest --tests '*MandarinRomanizerTest'`:
   **passed** against pinyin 0.4.0. The corpus covers 37 inputs, including tone
   marks, polyphonic phrases, traditional text, punctuation, whitespace, mixed
   scripts, and surrogate pairs. The dependent no-reflection server suite also passed.
3. After replacement, `./gradlew :shared:desktopTest --tests '*MandarinRomanizerTest'
   --tests '*LyricsRomanizerTest' --tests '*LocalDeviceServerTest'
   --tests '*DeviceConnectManagerIntegrationTest' --tests '*ListenTogetherManagerLifecycleTest'`:
   **70 tests passed**, zero failures/errors/skips. This includes all **52 server
   tests** (6 local server, 28 Device Connect, 18 Listen Together). The dependent
   `testServerWithoutReflection` independently passed the same 52 tests.
4. `./gradlew :desktopApp:verifyReleaseDistributableJars :shared:dependencyInsight
   --configuration desktopRuntimeClasspath --dependency kotlin-reflect
   :desktopApp:dependencyInsight --configuration jvmRuntimeClasspath
   --dependency kotlin-reflect`: **passed**, including compilation, ProGuard,
   jpackage, complete JAR integrity verification, and no matching reflection
   dependency in either real runtime configuration.
5. `python3 scripts/generate_mandarin_table.py`: **passed**; repeated generation
   produced the same SHA-256. Generator checks both downloaded artifacts and
   asserts the output is below 300,000 bytes.
6. `ktlint --format` on all changed Kotlin/Kotlin Gradle files and
   `git diff --check`: **passed**.
7. `build/desktop-slim/ComparePinyin.java`: **191,510 differential cases passed**,
   both against the built shared JAR and again against the shrunk distribution
   using its packaged Java runtime. Cases: all 65,536 BMP singletons, all 42,987
   old phrases individually and with boundary contexts, and 40,000 deterministic
   phrase concatenations/truncations. No output differences observed.
8. `python3 build/desktop-slim/smoke_packaged_server.py`: **passed**. Starts the
   actual packaged LocalDeviceServer with `io.ktor.development=true`, asserts
   kotlin-reflect cannot load, performs a real localhost WebSocket upgrade and
   text echo, shuts down, and checks the port is released. No unshrunk application
   or dependency JARs are on this smoke-test classpath. Because jlink strips the
   native `java` command, the harness copies only the matching JDK's launcher to
   `build/desktop-slim/runtime-smoke/bin`, using symlinks to the packaged modules,
   native libraries and configuration. The log prints the packaged `java.home`
   and the packaged shared JAR's code source.

Evidence: `build/desktop-slim/{baseline-build,old-tests,after-build,release-build,
release-verified,pinyin-differential,packaged-pinyin-differential,packaged-smoke}.log`.
Gradle XML results are under `shared/build/test-results/{desktopTest,testServerWithoutReflection}/`.
The scratch Java/Python harnesses and their inputs remain under `build/desktop-slim`.

## Failures and limits

- The broader `:desktopApp:build` invocation ran existing desktop tests and failed:
  141 tests, 12 failures, 1 skip. Failures originate from sandbox-denied writes to
  `/home/nyx/.config/metrolist`, `.local/share/metrolist`, and `.cache/metrolist`,
  including consequent static-initializer failures. They were not hidden or
  patched as part of this task. No UI tests were added or changed. The separate
  release build and the requested core suites passed.
- The first reflection-free ProGuard run failed on 16 references to four optional
  reflection helper classes. Adding only the four audited `-dontwarn` rules
  resolved this; the final release build passed.
- Attempting to reuse the entire JUnit suite on the shrunk package failed because
  test-only `MapSettings`/`ObservableSettings` and a test-only Ktor client overload
  are absent after shrinking. Those attempts are retained in packaged-test logs.
  The independent production-server smoke uses a Python socket client and needs
  none of those test-only APIs. Do not interpret the ordinary 52-test result as
  a claim that all 52 ran successfully on the minified package.
- No AppImage was built: size was measured through the user-approved alternative
  of before/after distribution JAR inventories. No graphical, cross-platform,
  physical-device, or end-to-end peer pairing session was exercised.
- No known pinyin output difference remains in the tested corpus. Existing
  linguistic mistakes and surrogate/non-CJK quirks are preserved deliberately;
  exhaustive equivalence for arbitrary strings is not claimed.

## Files changed

- `desktopApp/build.gradle.kts`: desktop dependency exclusion.
- `desktopApp/packaging-integrity.gradle.kts`: release dependency/resource checks.
- `desktopApp/proguard-rules.pro`: remove pinyin rules; exact optional Ktor warnings.
- `gradle/libs.versions.toml`: remove pinyin alias/version.
- `shared/build.gradle.kts`: dependency removal, real runtime exclusion, desktop
  data packaging, and reflection-free test configuration.
- `shared/src/desktopMain/kotlin/com/metrolist/shared/api/lyrics/romanizer/MandarinRomanizer.desktop.kt`:
  in-tree reader and compatible tokenization/phrase matching.
- `shared/src/jvmSharedMain/kotlin/com/metrolist/shared/deviceconnect/LocalDeviceServer.jvm.kt`:
  clarify that both platforms omit reflection (comment only).
- `shared/src/desktopTest/kotlin/com/metrolist/shared/api/lyrics/romanizer/MandarinRomanizerTest.kt`:
  captured core regression corpus.
- `scripts/generate_mandarin_table.py`: pinned, reproducible generator.
- `desktopApp/src/desktopMain/resources/romanization/mandarin.bin` and
  `APACHE-LICENSE.txt`, `UNICODE-LICENSE.txt`, `NOTICE.txt`: generated data and attribution.
- `docs/desktop-mandarin.md` and `docs/desktop-size-reduction.md`: design/provenance
  and measured validation report.
