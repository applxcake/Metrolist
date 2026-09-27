# Android APK size, measured at `f0bd6469c`

Measured 2026-09-27 (decimal bytes; 1 MiB = 1,048,576 bytes). The existing **debug** APK at `/home/nyx/projects/Metrolist-KMP/androidApp/build/outputs/apk/debug/androidApp-debug.apk` was copied before building anything: SHA-256 `9b94fac1306a1ff3693cc06a8400f80005922f1d5aecafb7c2ac8289162c9f49`, **111,430,669 bytes (106.27 MiB)**. At the same revision, `:androidApp:assembleRelease` built `androidApp/build/outputs/apk/release/androidApp-release-unsigned.apk`: SHA-256 `ecf079dcc206b00475a3d20f34cc8c6ae8631ac92dd01a99626ac03dab70bce8`, **24,700,006 bytes (23.56 MiB)**. This is a real R8/resource-shrunk **unsigned** release build, not a signed distribution APK or Play download. No signing credentials were used. An uninitialized `metroproto` submodule initially blocked compilation; `git submodule update --init metroproto` resolved it without modifying project code. Release build and Compose-resource APK verification passed.

## Where the bytes are

ZIP `compress_size` is the actual payload **inside the APK**, not a guess from dependency JAR sizes. DEX and `resources.arsc` here are stored (compressed size = uncompressed size); `.so` files and Compose string assets are deflated. Groups below are disjoint; ZIP overhead is file size minus the sum of payloads and includes headers, directory, alignment/padding, etc.

| Contents | Debug compressed | Debug uncompressed | Release compressed | Release uncompressed |
| --- | ---: | ---: | ---: | ---: |
| DEX (`classes*.dex`) | 100,566,296 | 100,566,296 | 16,936,332 | 16,936,332 |
| `resources.arsc` | 5,666,108 | 5,666,108 | 2,289,468 | 2,289,468 |
| `lib/<ABI>/*.so` | 1,790,008 | 3,424,240 | 2,821,789 | 6,422,820 |
| `res/` files | 1,652,587 | 2,112,943 | 1,293,693 | 1,400,115 |
| `assets/` | 1,363,025 | 3,850,202 | 1,145,108 | 3,877,680 |
| Other (manifest, metadata, `yt_ejs/`, etc.) | 145,242 | 469,967 | 145,924 | 482,957 |
| **ZIP entry payload subtotal** | **111,183,266** | **116,089,756** | **24,632,314** | **31,409,372** |
| ZIP overhead (not uncompressed file data) | **247,403** | — | **67,692** | — |
| **On-disk APK total** | **111,430,669** | — | **24,700,006** | — |

The debug APK is **86,730,663 bytes larger** than this unsigned release. The DEX delta alone is 83,629,964 bytes. Debug has 36 DEX files, release has 3. The five largest debug DEX files total **68,865,316 bytes**: `classes.dex` 18,580,496, `classes36.dex` 13,972,708, `classes34.dex` 13,134,212, `classes33.dex` 12,754,824, `classes35.dex` 10,423,076. The release's largest DEX is 15,491,964 bytes. DEX is 90.25% of the debug APK and 68.57% of the unsigned release. Debug DEX class descriptors identify Compose (`androidx.compose.foundation` 3,287 classes and `androidx.compose.material3` 3,198 in `classes.dex`), Media3/HTTP (`androidx.media3.exoplayer` 1,516, `io.ktor.client` 869 in `classes34.dex`), app code (`com.metrolist.shared` 2,921 in `classes13.dex`), InnerTubeX (`com.metrolist.innertubex` 865 in `classes35.dex`), Guava (`com.google.common` 2,137 in `classes35.dex`), and debug-only Chucker (`com.chuckerteam.chucker` 272 in `classes34.dex`). These are **class counts, not per-dependency byte totals**: each DEX mixes namespaces, shared strings and code, and the release is obfuscated/optimized. Assigning a DEX file's full byte size to one library would be false attribution.

### Native libraries: exact APK compressed bytes

| ABI | Debug `.so` total | Release `.so` total | Release raw `.so` bytes |
| --- | ---: | ---: | ---: |
| `arm64-v8a` | 452,379 | 706,322 | 1,757,648 |
| `armeabi-v7a` | 402,780 | 641,969 | 1,204,576 |
| `x86` | 475,965 | 757,658 | 1,732,228 |
| `x86_64` | 458,884 | 715,840 | 1,728,368 |
| **All four** | **1,790,008** | **2,821,789** | **6,422,820** |

| Library, all ABIs | Debug compressed | Release compressed | Why present |
| --- | ---: | ---: | --- |
| `libquickjs.so` | 1,759,573 | 1,642,033 | `:shared` → InnerTubeX `0.7.1` → `io.github.dokar3:quickjs-kt-android:1.0.14` |
| `libsentry.so` + `libsentry-android.so` | 0 | 1,150,802 | `androidApp` `releaseImplementation(io.sentry:sentry-android-ndk:8.51.0)` → `io.sentry:sentry-native-ndk:0.16.0` |
| `libandroidx.graphics.path.so` | 18,668 | 17,846 | Transitive `androidx.graphics:graphics-path:1.0.1` (Compose UI graph) |
| `libdatastore_shared_counter.so` | 11,767 | 11,108 | `androidx.datastore:datastore-core-android:1.3.0-alpha10` |

These library versions and paths occur in the resolved `debugRuntimeClasspath`/`releaseRuntimeClasspath`; native library contents match the resolved AARs by SHA-256. `shared/build.gradle.kts` also has a **desktop-only** FFmpeg platform artifact; no FFmpeg `.so` appears in either Android APK. Release native payload is larger because Sentry NDK is release-only, even though total release APK is far smaller.

### Resources, assets and duplication

* `shared/src/commonMain/composeResources/values*/strings.xml` is compiled both as Android resources (`androidApp/build.gradle.kts` adds that directory as `main.res`) and as Compose resources. The debug APK's 58 `strings.commonMain.cvr` files occupy **1,303,202 compressed / 3,704,205 raw bytes** (release **1,071,798 / 3,704,205**); all 59 Compose-resource entries occupy **1,312,921** debug / **1,081,517** release compressed bytes. Android `resources.arsc` also contains many other dependencies' resources, so its 5,666,108 / 2,289,468 bytes cannot honestly be labeled entirely as duplicate translations. `androidApp/build.gradle.kts` explicitly sets `bundle.language.enableSplit = false`; the measured APK is universal for languages.
* `res/` contributes **1,652,587** debug / **1,293,693** release bytes, including **1,317,251** debug / **1,209,719** release bytes of image entries. The 29 debug `app_icon*` files alone total **847,346** compressed bytes. R8 renames resource filenames in release, so that icon-name count is debug-only. One packaged font is **2,294 compressed / 3,316 raw bytes**, not a major cause.
* The Japanese Kuromoji IPADIC dictionary is **not inside either APK**: no dictionary/romanization asset entry exists. `shared/build.gradle.kts` strips the dictionary from its Android code-only artifact; `docs/OFFLINE_ROMANIZATION.md` documents the separate on-demand download into `noBackupFilesDir`. It can increase **post-download app data**, not the download APK. Desktop-only pinyin likewise is not an Android packaged asset. The JavaScript `yt_ejs/` runtime occupies **48,769 compressed bytes**, in the “Other” group.
* Hashing the **decompressed contents of every nonempty ZIP entry** found 45 debug duplicate-content groups (at most **47,440** repeated compressed payload bytes beyond one copy per group) and 19 release groups (at most **25,555**). The debug copies include the same 9,719-byte `logo.png` under `assets/composeResources/.../drawable/` and `res/drawable/`; most other repeats are small license/version/XML entries. These maxima exclude changes to ZIP headers/resource references and do **not** imply safe removable savings. Locale strings are not byte-identical duplicates of the Android resource table.

## Delivery and actionable conclusions

1. **Check which artifact people are comparing/distributing first.** The measured release is **24.70 MB** vs debug **111.43 MB**; enabling shrinking *again* cannot save that 86.73 MB. `androidApp/build.gradle.kts` already has `release.isMinifyEnabled = true`, `release.isShrinkResources = true`; debug has neither. Debug's Chucker dependency and all unshrunk transitive code are not the production size. A signed release has different signing overhead; this unsigned number is **not** a measured shipped download.
2. **ABI-specific delivery is a bounded, small next lever, not an 80 MB fix.** Both measured APKs contain the four ABIs above; `androidApp/build.gradle.kts` configures neither ABI splits nor filters and sets `jniLibs.useLegacyPackaging = true`. For an arm64-only release, the **maximum removable compressed native payload** from the other three ABIs is **2,115,467 bytes** (debug **1,337,629**); changing packaging, alignment, signing, and distribution format means an actual generated split/download can differ. A bundle/ABI split preserves other-device support but requires publishing and testing those artifacts. `bundle.language.enableSplit = false`; changing that only applies to bundle delivery and does not automatically remove Compose `.cvr` assets.
3. **Removing native features is not supported by this audit.** QuickJS is **1,642,033 release bytes across all ABIs** and Sentry is **1,150,802**; those are hard upper bounds on their *native payloads* only, not total APK savings after feature removal. QuickJS supports the InnerTubeX runtime; Sentry provides release crash reporting. Test actual behavior and a rebuilt release before considering any removal. Compose strings (**1,081,517 release bytes**) and images (**1,209,719**) are smaller ceilings; deleting translations/assets is not warranted just to chase debug size.
4. **Do not infer installed footprint from APK size.** The universal APK carries all four ABIs, but a given arm64 installation uses its **1,757,648 raw native bytes** for ABI extraction when legacy packaging applies, not all **6,422,820** raw bytes from every ABI. Installed APK copy, extracted native files, ART compiled/oat data, caches and any later dictionary download vary with device/install method. No baseline on-device footprint or Play-generated download was measured. The post-implementation emulator measurement below is separate from these baseline APK totals.

## Post-implementation check and incremental packaging

At the integrated onboarding, Listen Together and OpenRouter checkpoint, both debug and unsigned release builds passed again. These retained artifacts record the repackaging experiment (final deliverable hashes follow below):

| Artifact | APK bytes | ZIP payload bytes | ZIP overhead bytes | SHA-256 |
| --- | ---: | ---: | ---: | --- |
| Freshly packaged debug | 111,482,197 | 111,234,789 | 247,408 | `664b236215cbc873a4f9dd289216d27d78d92e74ad8cba4a64f179b7e5bc31c2` |
| Incrementally packaged debug | 117,106,238 | 111,234,697 | 5,871,541 | `776ea2c0106a75fb8f327ce18ae64deea59498a62f5fe9fd9d81c0547b99c309` |
| Unsigned release | 24,711,361 | 24,643,544 | 67,817 | `db8ea9efeff9611d3081408edc2453fbdb37b14e057d386e966c5adc0b5ddbc4` |

**Incremental APK packaging can also inflate a local debug artifact.** Inspecting the ZIP local-header offsets found unused/padding records between live entries, including gaps of 1,946,372, 1,310,595 and 1,163,852 bytes. Copying the generated debug APK aside, deleting only that generated output, then rerunning `:androidApp:assembleDebug` reduced the APK by **5,624,041 bytes**. ZIP overhead fell by **5,624,133 bytes**; the live payload changed by just 92 bytes. This is build-output fragmentation, not another bundled feature or dependency. No build configuration or app feature was removed. The new freshly packaged debug is only **51,528 bytes** larger than baseline; the new unsigned release is **11,355 bytes** larger.

On the running **API 36 x86_64 AVD**, installing that fresh debug APK with `adb install -r` produced **109,820 KiB** of allocated code-directory storage (`du -k`, includes the APK and extracted native files), of which the `lib` subtree was **936 KiB**. App user data was **880 KiB** at the fresh-onboarding snapshot, with no music/dictionary downloads. The earlier incremental install used **115,312 KiB** for its code directory. These are emulator filesystem allocations, not release/arm64 measurements, Settings-app totals, or ART storage outside the measured directories. Local evidence: `/tmp/metrolist-setup-task/final-size-data.json` and `android-final-installed-footprint.txt`.

After the final preference-key constant cleanup, the full verification passed again. The deliverable **debug APK is 111,482,645 bytes (111.48 MB)**, SHA-256 `1af000ff2eb5a0ad8b21077b87e9e36ff665d0d6e41222de8b5e25426cf7a44e`; the **unsigned release is 24,711,369 bytes (24.71 MB)**, SHA-256 `fec37aa6c2f29830bc26e46dca8960b73f0e4326fe69016dadff79cb90edd522`. The final debug was reinstalled on the AVD. Data: `/tmp/metrolist-setup-task/deliverable-size-data.json`. The earlier fresh/incremental debug and release experiment artifacts are retained locally as `integrated-debug-fresh-measured.apk`, `integrated-debug-incremental.apk`, and `integrated-release-measured.apk` in that directory.

## Reproduce

At `f0bd6469c`, initialize `metroproto`, run `JAVA_HOME=/usr/lib/jvm/java-25-temurin flock /tmp/metrolist-setup-gradle.lock ./gradlew :androidApp:assembleRelease --no-parallel --max-workers=2 --console=plain`, and verify artifact SHA-256 with `sha256sum`. No signing settings are required for the unsigned APK. For each artifact, the following standard-library ZIP audit reproduces the table's compressed payload and overhead (class/asset subtotals are obtained by filtering the entry paths):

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

Resolved provenance: `./gradlew :androidApp:dependencies --configuration debugRuntimeClasspath` (and `releaseRuntimeClasspath`). Measurement data and build logs are retained locally at `/tmp/metrolist-setup-task/size-data.json`, `/tmp/metrolist-setup-task/release-data.json`, and `/tmp/metrolist-setup-task/release-build.log`; the committed report needs only the two identified APKs to be reproduced.
