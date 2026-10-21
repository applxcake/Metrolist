# Running without kotlin-reflect

Android and desktop both exclude `kotlin-reflect` from their runtime classpaths. Ktor's server pulls it in transitively, but the app never uses the reflective paths. This saves about 0.5 MB of APK and 3.5 MB of desktop JARs. The exclusion is safe only while the invariants below hold.

Where the exclusion is configured:

- Android: `debugRuntimeClasspath`, `releaseRuntimeClasspath` and `benchmarkRuntimeClasspath` in `androidApp/build.gradle.kts`.
- Desktop: the desktop configurations in `shared/build.gradle.kts` and `desktopApp/build.gradle.kts`, including the runtime consumed by ProGuard and jpackage.

## Invariants

These were audited against Ktor 3.6.0.

- `LocalDeviceServer` (Device Connect, in `shared/src/jvmSharedMain`) is the **only** production `embeddedServer` caller. Listen Together uses a WebSocket client, and only its lifecycle tests start Ktor test servers.
- The server is built with `serverConfig { ... }` and direct lambda modules. Its default config is an empty `MapApplicationConfig`, so `ktor.application.modules` is absent and no named modules are loaded.
- `developmentMode = false` and empty watch paths are set explicitly, which disables auto-reload and the lambda-to-method lookup. The override must win even if a launcher sets `io.ktor.development=true`.
- Device Connect exchanges `Frame.Text` with generated kotlinx.serialization serializers, and Listen Together uses binary protobuf. Nothing calls the server's reflective `receive(KClass)` overload.
- Ktor's `typeInfo<T>()` uses stdlib `typeOf`, and `kotlin.reflect.javaType` is a stdlib API. Neither needs the full reflection library.

**Re-audit before** adding named modules, enabling reload, using `receive(KClass)` or reflective serialization, adding another `embeddedServer`, or upgrading Ktor.

## Dangling references

The minified Android APK is **not** free of references to missing reflection classes. Three helper classes are referenced by six invoke instructions, all in the optional Ktor paths that the invariants above keep unreachable:

| Missing helper | Ktor caller |
| --- | --- |
| `kotlin.reflect.full.KCallables` | `AutoReloadUtilsKt`, `CallableUtilsKt` |
| `kotlin.reflect.full.KClasses` | `CallableUtilsKt` |
| `kotlin.reflect.jvm.ReflectJvmMapping` | `AutoReloadUtilsKt`, `ServerHostUtilsKt`, `CallableUtilsKt` |

`androidApp/proguard-rules.pro` and `desktopApp/proguard-rules.pro` carry exactly four `-dontwarn` entries: these three, plus `KClassifiers` for the `receive(KClass)` overload that R8 removes. Keep that list narrow. The entries only acknowledge the audited helpers and do not make calling them safe. A new use of one of the same classes will not necessarily produce a new R8 warning, which is why the invariants matter.

## Enforcement

- `:shared:testServerWithoutReflection` runs `LocalDeviceServerTest`, `DeviceConnectManagerIntegrationTest` and `ListenTogetherManagerLifecycleTest` on the real desktop test classpath. It asserts that `ReflectionFactoryImpl` cannot load and forces `io.ktor.development=true`. `desktopTest` depends on it and excludes these three suites from its own test filter, so they run exactly once. The dedicated task uses its own `XDG_DATA_HOME`. To run one of these suites selectively, use `:shared:testServerWithoutReflection --tests <suite>`.
- `:desktopApp:verifyReleaseDistributableJars` rejects any `kotlin-reflect` JAR or a repackaged `ReflectionFactoryImpl` in the release distributable.
- `./gradlew :androidApp:dependencyInsight --configuration releaseRuntimeClasspath --dependency kotlin-reflect` should report nothing.

These are JVM tests and DEX reachability checks, **not** an ART runtime test. After changing the server, smoke-test Device Connect pairing and reconnect, plus Listen Together, on a minified Android release build.

## Measured effect

Measured on 2026-10-03, with unsigned universal release APKs differing only in the exclusion. The APK shrank by 522,615 bytes (15,177,214 to 14,654,599). Compressed DEX shrank by 524,689 bytes, and uncompressed DEX by 1,152,296. Native libraries and resources were byte-identical.

On desktop, removing kotlin-reflect (3,496,093 bytes) together with the pinyin stack (see [desktop-mandarin.md](desktop-mandarin.md)) cut the release distributable's JARs from 91,372,109 to 85,464,750 bytes. That is 5.91 MB, or 6.47%. This is a JAR inventory and must not be subtracted directly from AppImage size.
