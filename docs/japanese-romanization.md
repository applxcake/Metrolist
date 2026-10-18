# Japanese romanization

Android and desktop use Kuromoji 0.9.0 with its full IPADIC dictionary. When Japanese romanization is requested, the first attempt downloads the pinned Maven Central artifact over HTTPS. The application checks the archive SHA-256 before opening it, extracts only the eight required dictionary `.bin` resources, validates the complete set and installs it by atomic directory rename. Tokenizer classes are never loaded from the downloaded JAR.

The 13,343,016-byte source JAR has SHA-256 `24909fd751c0b439f7af5131b080eb65bc85062f0c4977ca4a71c76abe74e0b6`. This digest was checked against byte-identical copies from `repo.maven.apache.org` and `repo1.maven.org`. The extracted dictionary data is 33,426,790 bytes (31.88 MiB). The install is kept in Android's `noBackupFilesDir/japanese-dictionary` or desktop's `$XDG_DATA_HOME/metrolist/japanese-dictionary`; it is not stored in a cache directory. Failed, partial, and checksum-invalid downloads are discarded and retried next time. Without a usable dictionary, kanji lines remain unchanged rather than being presented as successfully romanized; kana-only lines still use the existing kana converter.

The shared source-level `Kuromoji IPADIC` dependency is stripped at build time to retain tokenizer `.class` files and its attribution only. `:shared:verifyKuromojiPackaging` checks that no dictionary `.bin` files remain and the generated engine JAR is under 1 MiB. Run it directly or through `:shared:check` to verify the packaging rule.

## iOS

iOS bundles the browserify `build/kuromoji.js` engine from npm `kuromoji@0.1.2` (Apache-2.0), rather than downloading or evaluating engine code. The 307,967-byte source bundle SHA-256 is `ab0ac10f1c4a9b5e246e63e57b04ba14d3a6148cd7e8d62cb97a960d4f85a3e6`; the npm tarball SHA-512 is `5747547fe0b62e970f1178681cb300a29fdb3a1b75e83cabfa60e2204dfdc97defa9abbba7cd037bf92816aa624dc2f5cf375995cdf1b8767cbb98236117c569` (matching npm integrity `V0dUf+C2LpcPEXhoHLMAop/bOht16Dyr+mDiIE39yX3vqau7p80De/koFqpiTcL1zzdZlc3xuHZ8u5gjYRfFaQ==`). npm metadata pins the source to immutable Git commit `d0357c1427acb912815fc8ab59f284dd08bad0fa`. The Xcode app target includes the checked-in bundle, the local JavaScriptCore bootstrap, and both upstream license/notice files; `:shared:verifyIosKuromojiPackaging` verifies the engine and bootstrap hashes and that no dictionary payload is bundled.

The complete 12-file IPADIC payload (17,791,956 compressed bytes) is downloaded only when text needs Japanese kanji readings; kana-only text uses the existing converter without waiting for a dictionary. Each `.dat.gz` URL is derived from the fixed HTTPS `raw.githubusercontent.com` host and pinned commit, redirects are disabled, and every file is size-bounded and SHA-256 checked before atomic installation under Application Support. The dictionary directory is excluded from device backups. A version/hash manifest, complete-file checks, one serialized installer, an overall timeout, and a staging-directory rename prevent partial or corrupt installs from being used. Failed/offline attempts leave no usable partial install; kanji lines remain unchanged until a verified tokenizer is ready.

The native `JavaScriptCore` context runs off the UI thread and serializes tokenizer access. Its XMLHttpRequest shim only serves the twelve verified local dictionary names, with per-file and total limits; it has no general network or filesystem bridge. Kuromoji's own gunzip code expands the data in JavaScriptCore, and the temporary base64 dictionary map is cleared as soon as the tokenizer has initialized. Only the tokenizer remains resident. Token readings and pronunciation are passed through the existing kana-to-romaji converter, preserving Japanese segmentation and punctuation. Provider-supplied romanization and word timings continue through the existing repository logic unchanged.

The engine and dictionary provenance was checked against the published npm tarball and its pinned Git commit. The raw GitHub `.dat.gz` files match the corresponding files in the npm archive byte-for-byte. The upstream Kuromoji JavaScript license and IPADIC notice, including the NAIST warranty disclaimer and ICOT Free Software terms, are included in the iOS app bundle.

## Attribution

Kuromoji is Copyright 2010-2015 Atilika Inc. and contributors, licensed under Apache License 2.0. Kuromoji.js is Copyright 2014 Takuya Asano and contributors, licensed under Apache License 2.0. The IPADIC data is `mecab-ipadic-2.7.0-20070801`; its notice and terms are in `shared/src/iosMain/resources/kuromoji-NOTICE.md` from the Kuromoji.js package. The reduced JVM engine JAR retains `META-INF/LICENSE.md`, `META-INF/NOTICE.md`, and `META-INF/CONTRIBUTORS.md` from the original Kuromoji artifact.

## Verification

- `node scripts/check-ios-kuromoji.mjs` downloads and verifies the pinned dictionary files, then runs the exact vendored engine/bootstrap in an isolated Node VM without `require`, `window`, or DOM APIs. It checks checksum/truncation/size failures, offline and missing-resource behavior, bridge allowlisting, and Japanese/mixed-kana token readings.
- `./gradlew --max-workers=2 :shared:verifyIosKuromojiPackaging :shared:compileKotlinIosArm64` validates the packaged engine assets and compiles the iOS implementation.
- `./gradlew --max-workers=2 :shared:desktopTest` runs the installer safety/concurrency tests and Japanese kanji, kana, spacing, and language-routing regressions.
- `./gradlew --max-workers=2 :shared:verifyKuromojiPackaging` checks that JVM packaging excludes dictionary data.
- `./gradlew --max-workers=2 :androidApp:assembleDebug :desktopApp:build` checks Android and desktop packaging.
- iOS source compilation and the isolated Node engine check pass on Linux. Executing iOS tests, validating the bundled resources in an actual app, and device/runtime testing require macOS/Xcode and an iOS device or simulator.
