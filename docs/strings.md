# Strings and translations

## One catalog, two consumers

Every user-facing string lives in `shared/src/commonMain/composeResources/values*/strings.xml`. Add English only to `values/strings.xml`. Locale files are generated or come from Weblate, so do not hand-edit them.

- Desktop and shared Compose code use `Res.string.<key>` from `com.metrolist.shared.generated.resources`.
- Android compiles only the catalog keys it references. `:androidApp:generateAndroidStrings` scans non-test sources in `androidApp/src` and `shared/src/androidMain` for `R.string.x`, `R.plurals.x`, `@string/x` and `@plurals/x`. It writes those keys for every locale into a generated resource directory. A referenced key missing from the base catalog fails the build.
- Gradle derives Android's `BuildConfig.BUNDLED_LANGUAGE_TAGS` from the `values-*` directories at configuration time. Adding a locale directory is enough. Never hardcode a language list.

Hinglish uses `values-b+hi+Latn` with the tag `hi-Latn`, so Compose selects Hindi plural rules and Latin-script translations. The former `hin` app-language selection is read as `hi-Latn`, including restored settings; Android also migrates its cached locale tag before wrapping a context. Translation imports map the upstream `values-hin` directory to this script-qualified catalog.

`:shared:prepareComposeResourceAliases` copies the catalog for Compose. It generates Indonesian `values-id` from `values-in` and Hebrew `values-he` from `values-iw`. Compose matches locale qualifiers literally. Desktop, iOS and newer Android versions use the modern codes, while older Android versions use the legacy codes. Both aliases use the same source translations. Edit and import only the original catalog directories.

Onboarding notification copy describes playback and downloads. The Android and desktop Playback step describes the TV and speaker playback switch. Global search's empty-state copy names YouTube Music; it is separate from library search. Search section headings use plural category labels, including the localized episode filter label; individual episode labels remain singular.

The token privacy warning promises screenshot blocking only on Android. Desktop and iOS use the generic warning to keep the token private, since they cannot prevent ordinary screenshots.

Shared chip shelves use `chip_content_description` to identify each label as a chip to screen readers, alongside selection and click semantics.

The Downloaded collection's menu uses `remove_all_downloads` to make the scope explicit. Individual songs and other collections retain `remove_download`.

## Escapes

Compose desktop renders Android-only escapes literally. Use a plain `'` instead of `\'`, and a single `%` where Android would want `%%`. `scripts/check_compose_resource_escapes.py` checks the full catalog in CI. The pre-commit hook uses its `--staged` mode to check changed XML from the Git index, including malformed XML, without reading unstaged changes. The import script handles a small set of percent-format keys through `CROSS_PLATFORM_PERCENT_RESOURCES`.

The Android catalog generator converts plain apostrophes to `\u0027` in text, including plural items and nested markup, so AAPT can compile them without changing the shared catalog.

## Translation mechanics

Run `python3 scripts/check_translation_mechanics.py` after catalog changes. CI checks indexed placeholder types against the base and requires all CLDR 48 cardinal categories, including fractional and million-count forms. Fixed single-count and dual forms may spell out the selection count argument; other placeholders must match. Identical plural text is valid for invariant words and abbreviations, so wording still needs translator review.

Use `--missing-report /tmp/missing-translations.json` to list missing keys per locale without adding translations. The report compares each catalog directly with the base, including regional catalogs. Keep missing translations in Weblate; use explicit `null` for untranslated KMP-only table entries.

## Importing official translations

Part of the locale data comes from the official Metrolist Android app at a pinned revision. Credits are in [translation-attribution.md](translation-attribution.md).

```bash
python3 scripts/import_official_translations.py --source ../Metrolist          # write
python3 scripts/import_official_translations.py --source ../Metrolist --check  # verify only
```

- `--source` defaults to a sibling `../Metrolist` checkout.
- The source revision must already be recorded in `docs/translation-attribution.md`, or the script refuses to run. Update the attribution first when moving to a new revision.
- `--refresh-existing` replaces existing translations with the pinned source's values. Without it, existing translations are kept.
- KMP-only strings with no upstream equivalent are listed in `scripts/kmp_only_base_strings.xml`. Their translations live in `scripts/kmp_translations.json`, which has one row per resource in `resources` order. An explicit `null` means "use the base English", which keeps English text only in `values/strings.xml`. Missing locales are errors.
- `RENAMED_RESOURCES` and `COMPATIBLE_CHANGED_RESOURCES` in the script map official keys onto KMP keys whose meaning did not change.
- Every generated file carries a header with the source revision and a pointer to the attribution. Keep those headers.

The importer preserves wording while making spaces after spaced `/`, `·` and `-` separators non-breaking, and keeping numeric values attached to measurement symbols such as `dB`, `ms`, `Hz` and file-size units. Keep the same spacing in the base catalog and runtime formatting.

Reviewed wording corrections live in `SOURCE_TRANSLATION_CORRECTIONS` in the import script. Keys of `(locale directory, resource name, old normalized text)` apply only to that locale and exact text, including individual plural items. Keep placeholders and command syntax intact. A correction for one old spelling does not replace newer Weblate wording.

`scripts/test_import_official_translations.py` covers the generator without an official-app checkout, and it runs in repository checks and iOS CI.

## Pruning unused strings

`python3 scripts/find_unused_strings.py` lists unreferenced base keys. With `--apply`, it removes them from every catalog without rewriting the remaining bytes. Any literal mention anywhere protects a key. A literal dynamic prefix such as `"settings_" + name` protects all matching keys. The script never rewrites source code.
