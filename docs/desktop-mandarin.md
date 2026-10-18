# Desktop Mandarin data

Run `python3 scripts/generate_mandarin_table.py` from any directory to reproduce
`desktopApp/src/desktopMain/resources/romanization/mandarin.bin`. Downloads and
scratch output stay in `build/desktop-slim`; both inputs are pinned by SHA-256.
No network access or third-party romanization library is needed at runtime.
The shared desktop JAR packages this resource directory, including both licenses
and the attribution notice. Android and iOS implementations are unchanged.

The base readings come from [Unicode Unihan 17.0.0](https://www.unicode.org/Public/17.0.0/ucd/Unihan.zip)
`kMandarin`, distributed under the [Unicode License V3](https://www.unicode.org/license.txt).
The complete reachable phrase dictionary and compatibility readings come from
[pinyin 0.4.0](https://github.com/houbb/pinyin), whose published POM declares
Apache License 2.0. Its [license](https://github.com/houbb/pinyin/blob/master/LICENSE.txt)
and a modification/attribution notice are included with the generated data.
The generator retains the old BMP repertoire, selects the old first reading
where it differs from Unihan (210 overrides), and retains missing legacy
readings. It does not substitute frequency-based defaults: doing that would
change existing lyrics.

The 264,352-byte **uncompressed** table includes 26,736 character readings and
42,985 reachable phrases. It preserves the old longest-phrase-first selection,
tone marks, neutral tones, separators, punctuation cleanup, traditional readings,
and treatment of non-CJK runs. It retains all reachable phrase keys, even when
pronunciation is identical to individual characters: removing such keys can
change segmentation at the next phrase boundary.

Compatibility also retains known limitations: traditional phrases are not first
simplified, some Latin/non-CJK runs split into characters, and supplementary
characters (including emoji) split into UTF-16 surrogate units. These are
intentional compatibility choices, not claims of linguistically ideal output.
Improving them requires an explicit behavior change and revised expectations.

## Binary format (MPY1)

All multi-byte header fields are big-endian. The header contains the magic,
16-bit syllable count and length-prefixed UTF-8 syllables, 16-bit phrase alphabet
count and UTF-16 characters, 8-bit syllable/alphabet index widths, 16-bit character
run count, and 32-bit phrase count. Syllables contain no NUL or supplementary
characters, so Java `readUTF` reads their ordinary UTF-8 encoding.

The remaining bits are MSB-first, with zero padding only at EOF. Character runs
contain a 16-bit start and length followed by syllable indices. Sorted phrases
contain 4-bit shared-prefix and suffix lengths, alphabet indices for the suffix,
and one bit per character indicating whether a syllable index overrides the
character's default. This preserves the entire dictionary without bundling
alternate readings, a tokenizer library, or the unused word-frequency database.

## Verification

`MandarinRomanizerTest` holds a 37-input core corpus captured against pinyin
0.4.0 before replacement: polyphonic phrases, traditional text, tone marks,
mixed scripts, surrogate pairs, whitespace, punctuation and empty input. When
the table was introduced, a differential run of 191,510 cases matched the old
library exactly. It covered every BMP singleton, every old phrase alone and with
boundary context, and 40,000 phrase concatenations and truncations. The run was
repeated against the shrunk distribution. Treat any output change as a behavior
change.

The generator checks both pinned downloads, is reproducible (same SHA-256 on
repeated runs), and asserts the output stays under 300,000 bytes.
`:desktopApp:verifyReleaseDistributableJars` requires `romanization/mandarin.bin`
and rejects the old pinyin, nlp-common and heaven JARs. Removing them saved about
2.67 MB of release JARs, while the shared desktop JAR grew by 259,135 bytes.
