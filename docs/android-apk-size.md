# Android APK size

Historical measurements at `f0bd6469c` on 2026-09-27, using decimal bytes and the ZIP `compress_size` of each entry, which is the actual payload inside the APK. These predate the QuackJS-backed InnerTubeX v0.11.0 migration, which removes QuickJS; no post-migration APK size has been measured here.

## Debug is not the shipped size

| | Debug | Unsigned release |
| --- | ---: | ---: |
| APK | 111,430,669 | 24,700,006 |
| DEX | 100,566,296 (36 files) | 16,936,332 (3 files) |
| `resources.arsc` | 5,666,108 | 2,289,468 |
| Native `.so` (all ABIs) | 1,790,008 | 2,821,789 |
| `res/` | 1,652,587 | 1,293,693 |
| `assets/` | 1,363,025 | 1,145,108 |

The 86.7 MB gap is almost entirely unshrunk DEX. Release already sets `isMinifyEnabled` and `isShrinkResources`, so there is nothing more to gain from "turning on shrinking". Before discussing size, check which artifact is being compared. Debug also bundles Chucker and all unshrunk transitive code.

DEX class counts can show which namespaces dominate (Compose, Media3, Ktor, Guava, InnerTubeX, app code). They are **not** per-library byte totals. Each DEX mixes namespaces and shared strings, so attributing a whole DEX file to one library is wrong.

## Where release bytes went in that build

- **Native code.** All four ABIs ship, about 640 to 760 KB each. `libquickjs.so` (InnerTubeX's JS runtime) is 1,642,033 bytes across ABIs. Sentry NDK, which is release-only, is 1,150,802. Native payload is larger in release than debug for that reason. Desktop FFmpeg is not in either APK.
- **Strings.** The shared catalog appears twice. Android compiles the referenced subset as resources (see [strings.md](strings.md)), and Compose packages the full catalog as `.cvr` assets, about 1.08 MB. `bundle.language.enableSplit = false`, so the APK carries every language.
- **Images.** About 1.2 MB in release. In debug, the 29 `app_icon*` files alone are 847 KB.
- **Japanese dictionary.** Not in the APK. It is downloaded on demand into `noBackupFilesDir`. See [japanese-romanization.md](japanese-romanization.md).

## What would and would not help

- ABI-specific delivery is the only meaningful remaining lever. Removing the three non-arm64 ABIs saves at most 2,115,467 compressed bytes. Releases intentionally ship one universal APK, so this would mean publishing and testing per-ABI artifacts.
- QuickJS has since been replaced by QuackJS. The historical native payload is not a measurement of the migration's APK savings. Sentry remains part of the release runtime.
- Deleting translations or images to chase size is not warranted.
- Installed footprint is not APK size. A device extracts only its own ABI's natives (about 1.76 MB raw on arm64 with legacy packaging), and ART data, caches and downloads vary.

## Incremental packaging inflates local debug APKs

Incremental packaging leaves unused records and padding inside the ZIP. Gaps of 1 to 2 MB were seen, and one debug APK was 5.6 MB larger than a fresh package with identical payload. Delete `androidApp/build/outputs/apk/debug/` and re-assemble before measuring.

## Reproduce

Build `:androidApp:assembleRelease`; no signing is required for the unsigned APK. Then sum the entries by group:

```bash
python3 - androidApp/build/outputs/apk/release/androidApp-release-unsigned.apk <<'PY'
import collections, hashlib, os, sys, zipfile
path = sys.argv[1]
with zipfile.ZipFile(path) as archive:
    entries = [e for e in archive.infolist() if not e.is_dir()]
    group = lambda n: ('DEX' if n.endswith('.dex') and n.startswith('classes') else
                       'native' if n.startswith('lib/') else
                       'assets' if n.startswith('assets/') else
                       'res/' if n.startswith('res/') else
                       'resources.arsc' if n == 'resources.arsc' else 'other')
    sizes = collections.defaultdict(lambda: [0, 0])
    for e in entries:
        sizes[group(e.filename)][0] += e.compress_size
        sizes[group(e.filename)][1] += e.file_size
    print(dict(sizes))
    print('ZIP overhead:', os.path.getsize(path) - sum(e.compress_size for e in entries))
    print('SHA-256:', hashlib.sha256(open(path, 'rb').read()).hexdigest())
PY
```

Use `./gradlew :androidApp:dependencies --configuration releaseRuntimeClasspath` to trace where a native library comes from. Removing kotlin-reflect later saved another 0.5 MB; see [kotlin-reflect.md](kotlin-reflect.md#measured-effect).
