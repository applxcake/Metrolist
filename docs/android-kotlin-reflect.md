# Android without kotlin-reflect

Verified in the `size-reflect` worktree on 2026-10-03 with Ktor 3.6.0.
Keep Ktor CIO/WebSockets and the Android runtime exclusion. No reflection shim or
replacement server is needed for the application's current server paths.

The starting checkout already contained the exclusion in
`androidApp/build.gradle.kts`, explicit `developmentMode = false` and empty watch
paths in `LocalDeviceServer.jvm.kt`, and `testServerWithoutReflection`. This change
narrows the R8 suppressions, verifies reflection is absent inside the test JVM,
isolates that test task's data directory, and records the release audit. It does
not claim a new size saving relative to that already-excluded checkout.

## Reachability and minification

The inspected sources are the resolved Ktor 3.6.0 source JARs, not assumptions
about an older Ktor release.

- `LocalDeviceServer` is the only production `embeddedServer` caller. Device
  Connect uses it; Listen Together uses a WebSocket client. Listen Together's
  lifecycle tests additionally start local Ktor test servers.
- `serverConfig { ... }` creates a default environment backed by an empty
  `MapApplicationConfig`. It does not load named modules from application files
  or system properties. `ktor.application.modules` is therefore absent.
- `EmbeddedServer.modules` wraps the supplied application lambda directly when
  development mode is false. Named-module loading and lambda-to-method lookup
  are separate branches. Empty watch paths also disable file watching.
- `ModuleParametersInjector` is lazy and only consumed by the named-module
  loader. Its `KParameter` interface belongs to kotlin-stdlib; the interface
  alone does not require kotlin-reflect.
- Device Connect exchanges `Frame.Text` with generated kotlinx.serialization
  serializers; Listen Together exchanges binary protobuf frames. Neither calls
  the server's reflective `receive(KClass)` overload. That overload's
  `starProjectedTypeBridge`/`KClassifiers` dependency was removed by R8.
- Ktor's reified `typeInfo<T>()` uses stdlib `typeOf` (with Ktor's own catch for
  unavailable type information). JVM `TypeInfo.instanceOf` uses Java reflection;
  `kotlin.reflect.javaType` here is the stdlib API, distinct from
  `kotlin.reflect.jvm.ReflectJvmMapping` in the full reflection library.

The minified APK is **not free of dangling references**. DEX type tables across
both DEX files contain exactly three absent reflection helper classes and six
invoke instructions, all in these optional Ktor paths:

| Missing helper | Surviving caller (R8 name) | Invocations |
| --- | --- | ---: |
| `kotlin.reflect.full.KCallables` | `AutoReloadUtilsKt` (`je0`), `CallableUtilsKt` (`z31`) | 2 |
| `kotlin.reflect.full.KClasses` | `CallableUtilsKt` (`z31`) | 1 |
| `kotlin.reflect.jvm.ReflectJvmMapping` | `AutoReloadUtilsKt` (`je0`), `ServerHostUtilsKt` (`s99`), `CallableUtilsKt` (`z31`) | 3 |

R8 mapping plus `dexdump -d` confirm the guards survive minification:
`LocalDeviceServer.start` (`uj5.a`) creates the empty config and writes literal
zero to the development flag (`ax0.m`, instruction offset `0069`). The merged
module-loading coroutine (`rt2.invokeSuspend`) checks that flag at `08cb` and
skips `ServerHostUtilsKt.methodName` at `08d1` when false. Its named-module list
comes from the empty config's `ktor.application.modules` lookup at `0873`.
Consequently these six invokes are unreachable under the current application
configuration. The full `ReflectionFactoryImpl` implementation is absent from
the final mapping/APK; it is present in the with-reflection control build.

This is source/DEX reachability evidence and JVM runtime coverage, **not an ART
runtime test**. Adding named modules, enabling reload, using `receive(KClass)`,
reflective serialization, or upgrading Ktor requires repeating this audit.
The four exact `-dontwarn` entries acknowledge the audited optional helpers;
they do not make calling those helpers safe. New uses of the same helper classes
will not necessarily produce a new R8 warning.

## Controlled size measurement

Both artifacts are unsigned universal release APKs with the same source,
resources, native libraries and DEX compression. The control was built first by
temporarily removing only Android's kotlin-reflect exclusion, then restoring it
for the final build. The checkout's other size changes were preserved. Therefore
these numbers should not be subtracted from the older 25.27 MB uncompressed-DEX
baseline or added to that audit's 1,055,150-byte saving.

| Measurement | With reflection | Without reflection | Reduction |
| --- | ---: | ---: | ---: |
| APK bytes | 15,177,214 | 14,654,599 | **522,615** |
| Compressed DEX bytes | 7,814,522 | 7,289,833 | 524,689 |
| Uncompressed DEX bytes | 16,404,496 | 15,252,200 | 1,152,296 |
| ZIP overhead bytes | 65,956 | 65,505 | 451 |

Small Sentry mapping-asset/metadata changes account for the difference between
DEX savings and total APK savings. Sentry's `libsentry.so` and
`libsentry-android.so` remain in all four existing ABI directories. All 22 native
library entries are byte-identical between the two APKs; native,
`resources.arsc`, and `res/` payload sizes are identical. No ABI splits were added.

SHA-256:

- With reflection: `217d612127f20c44c1c800e8e9f360db0940759b3b3fc6d86763b9815a6282c8`
- Without reflection: `6ad05afbd723c3f42437782d97a154d54fc86ff4267da7f0284193c676bce093`

## Verification

Commands run sequentially, with at most one Gradle invocation from this worker:

```sh
./gradlew :androidApp:assembleRelease --max-workers=2
./gradlew :androidApp:assembleRelease --max-workers=2 -Pkotlin.compiler.execution.strategy=in-process
./gradlew :shared:desktopTest --tests '*LocalDeviceServerTest' --tests '*DeviceConnectManagerIntegrationTest' --tests '*ListenTogetherManagerLifecycleTest' :desktopApp:compileKotlinJvm --max-workers=2 -Pkotlin.compiler.execution.strategy=in-process
./gradlew :androidApp:dependencyInsight --configuration releaseRuntimeClasspath --dependency kotlin-reflect :shared:dependencyInsight --configuration desktopRuntimeClasspath --dependency kotlin-reflect --max-workers=2
ktlint --format shared/build.gradle.kts shared/src/desktopTest/kotlin/com/metrolist/shared/deviceconnect/LocalDeviceServerTest.kt
./gradlew :androidApp:assembleRelease :shared:testServerWithoutReflection --max-workers=2 -Pkotlin.compiler.execution.strategy=in-process
```

- Both release builds passed, including R8, release lint and Compose-resource
  packaging verification.
- `desktopTest` depends on `testServerWithoutReflection`. Each ran 52 tests:
  LocalDeviceServer 6, DeviceConnectManagerIntegration 28, and
  ListenTogetherManagerLifecycle 18; zero failures, errors or skips.
- The reflection-free process asserts `Class.forName` cannot load
  `ReflectionFactoryImpl`, while forcing `io.ktor.development=true` to exercise
  the production server's explicit override. These are backend tests only.
- Desktop app compilation task passed from the Gradle build cache. Dependency insight confirms Android release
  has no kotlin-reflect dependency and desktop retains kotlin-reflect 2.3.21
  through ktor-server-core 3.6.0.
- The first attempt failed because the Opus submodule files were not yet
  available to CMake. They were present on retry; no Opus source was changed.
  The baseline also encountered a sandbox-denied Kotlin daemon marker write;
  Gradle's compiler fallback succeeded. Later builds used in-process compilation.
- No device/emulator execution or signed release installation was performed.
  A human should smoke-test Device Connect pairing/reconnect and Listen Together
  using the minified release on Android before distribution.

Local evidence is retained under `build/reflect-audit/`: both APKs, complete R8
mappings, build/test/dependency logs, `*-dex.json` measurements,
`dangling-reflection-instructions.txt`, and `server-dex.txt`. The standard-library
`inspect_dex.py` scans every DEX type/class-definition table; `disassemble.py`
uses Android SDK 37's dexdump and the matching R8 mapping to attribute every
missing-helper invoke. Test XML is under
`shared/build/test-results/{desktopTest,testServerWithoutReflection}/`.
