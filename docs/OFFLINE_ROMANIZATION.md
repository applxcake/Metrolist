# Offline Japanese romanization

Android and desktop use Kuromoji 0.9.0 with its full IPADIC dictionary. When Japanese romanization is requested, the first attempt downloads the pinned Maven Central artifact over HTTPS. The application checks the archive SHA-256 before opening it, extracts only the eight required dictionary `.bin` resources, validates the complete set and installs it by atomic directory rename. Tokenizer classes are never loaded from the downloaded JAR.

The 13,343,016-byte source JAR has SHA-256 `24909fd751c0b439f7af5131b080eb65bc85062f0c4977ca4a71c76abe74e0b6`. This digest was checked against byte-identical copies from `repo.maven.apache.org` and `repo1.maven.org`. The extracted dictionary data is 33,426,790 bytes (31.88 MiB). The install is kept in Android's `noBackupFilesDir/japanese-dictionary` or desktop's `$XDG_DATA_HOME/metrolist/japanese-dictionary`; it is not stored in a cache directory. Failed, partial, and checksum-invalid downloads are discarded and retried next time. Without a usable dictionary, kanji lines remain unchanged rather than being presented as successfully romanized; kana-only lines still use the existing kana converter.

The shared source-level `Kuromoji IPADIC` dependency is stripped at build time to retain tokenizer `.class` files and its attribution only. `:shared:verifyKuromojiPackaging` checks that no dictionary `.bin` files remain and the generated engine JAR is under 1 MiB. Run it directly or through `:shared:check` to verify the packaging rule.

## iOS limitation

The public iOS text-analysis APIs do not expose Japanese kanji readings, and Foundation's generic Han-to-Latin transform can return Mandarin for Japanese input. To avoid incorrect readings, iOS currently preserves lines containing kanji and only romanizes kana. It does not download or bundle IPADIC. Full on-device kanji romanization still needs a native Japanese dictionary/tokenizer implementation; iOS compile succeeds, but this behavior is intentionally not claimed as supported.

## Attribution

Kuromoji is Copyright 2010-2015 Atilika Inc. and contributors, licensed under Apache License 2.0. The IPADIC data is `mecab-ipadic-2.7.0-20070801`; its notice, including the NAIST warranty disclaimer and ICOT Free Software terms, is in Kuromoji's `META-INF/NOTICE.md`. The reduced engine JAR retains `META-INF/LICENSE.md`, `META-INF/NOTICE.md`, and `META-INF/CONTRIBUTORS.md` from the original artifact.

## Verification

- `./gradlew --max-workers=2 :shared:desktopTest` runs the installer safety/concurrency tests and Japanese kanji, kana, spacing, and language-routing regressions.
- `./gradlew --max-workers=2 :shared:verifyKuromojiPackaging` checks that packaged engine code excludes dictionary data.
- `./gradlew --max-workers=2 :androidApp:assembleDebug :desktopApp:build` checks Android and desktop packaging.
- iOS main and test source compilation succeeds with the Kotlin/Native compiler; executing `iosTest` and full Xcode/device verification require macOS/Xcode.
