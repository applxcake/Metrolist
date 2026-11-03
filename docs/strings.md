# Strings and translations

## One catalog, two consumers

Every user-facing string lives in `shared/src/commonMain/composeResources/values*/strings.xml`. These catalogs are the single source of truth. Add English only to `values/strings.xml`. Translations in `values-*/strings.xml` are maintained only through [Weblate](https://translate.metrolist.cc/projects/metrolist-kmp/metrolist-kmp/), so do not hand-edit them.

- Desktop and shared Compose code use `Res.string.<key>` from `com.metrolist.shared.generated.resources`.
- Android compiles only the catalog keys it references. `:androidApp:generateAndroidStrings` scans non-test sources in `androidApp/src` and `shared/src/androidMain` for `R.string.x`, `R.plurals.x`, `@string/x` and `@plurals/x`. It writes those keys for every locale into a generated resource directory. A referenced key missing from the base catalog fails the build.
- Gradle derives Android's `BuildConfig.BUNDLED_LANGUAGE_TAGS` from the `values-*` directories at configuration time. Adding a locale directory is enough. Never hardcode a language list.

Hinglish uses `values-b+hi+Latn` with the tag `hi-Latn`, so Compose selects Hindi plural rules and Latin-script translations. The former `hin` app-language selection is read as `hi-Latn`, including restored settings; Android also migrates its cached locale tag before wrapping a context. The original import mapped upstream `values-hin` to this script-qualified catalog.

Android and desktop app-language choices use each locale's own display name, including script and regional variants. The system-default choice uses the current UI language. Hinglish uses the locale name for `hi-Latn`, without a translated label override.

`:shared:prepareComposeResourceAliases` copies the catalog for Compose. It generates Indonesian `values-id` from `values-in` and Hebrew `values-he` from `values-iw`. Compose matches locale qualifiers literally. Desktop, iOS and newer Android versions use the modern codes, while older Android versions use the legacy codes. Both aliases use the same source translations. Weblate updates only the original catalog directories.

Onboarding notification copy describes playback and downloads. The Android and desktop Playback step describes the TV and speaker playback switch. Global search's empty-state copy names YouTube Music; it is separate from library search. Search section headings use plural category labels, including the localized episode filter label; individual episode labels remain singular.

The dismissible token warning states that the token contains sensitive data and must not be shared. Android still blocks screenshots for the entire token screen; desktop and iOS cannot prevent ordinary screenshots.

Shared chip shelves use `chip_content_description` to identify each label as a chip to screen readers, alongside selection and click semantics.

The Downloaded collection's menu uses `remove_all_downloads` to make the scope explicit. Individual songs and other collections retain `remove_download`.

## Escapes

Compose desktop renders Android-only escapes literally. Use a plain `'` instead of `\'`, and a single `%` where Android would want `%%`. `scripts/check_compose_resource_escapes.py` checks the full catalog in CI. The pre-commit hook uses its `--staged` mode to check changed XML from the Git index, including malformed XML, without reading unstaged changes. Strings that combine formatting arguments and a literal percent sign pass the percent sign as a separate indexed string argument.

The Android catalog generator converts plain apostrophes to `\u0027` in text, including plural items and nested markup, so AAPT can compile them without changing the shared catalog.

## Translation mechanics

Add new English strings only to `values/strings.xml`, including strings used only by KMP. Translators add and revise locale entries through Weblate. Missing translations fall back to the base English resources at runtime; leave them absent from locale catalogs instead of copying English into them. Content-language and country settings still follow the selected or system locale.

Crash recovery UI and report/export text always use the base English resources so maintainers can read reports across locales. Set `translatable="false"` on every `crash_*` resource and `database_downgrade` in `values/strings.xml`, and remove these keys from every `values-*/strings.xml` catalog. Weblate skips non-translatable source strings. Use crash-specific keys for actions and update status text shared with translated screens. `generateAndroidStrings` preserves the attribute; Compose falls back to the base catalog because locale entries are absent. The translation validator rejects translated crash resources and excludes non-translatable resources from its missing-key report.

Run `python3 scripts/check_translation_mechanics.py` after catalog changes. CI checks indexed placeholder types against the base and requires all CLDR 48 cardinal categories, including fractional and million-count forms. Fixed single-count and dual forms may spell out the selection count argument; other placeholders must match. Identical plural text is valid for invariant words and abbreviations, so wording still needs translator review.

Use `--missing-report /tmp/missing-translations.json` to list missing keys per locale without adding translations. The report compares each catalog directly with the base, including regional catalogs. Complete missing translations in Weblate.

## Translation provenance

Part of the locale data was originally imported from the official Metrolist Android app at the revision recorded in [translation-attribution.md](translation-attribution.md). These translations and KMP contributions now live directly in the shared catalogs and are maintained in Weblate. Builds read the shared catalogs directly, without an import or locale-generation step. The restored photo viewer also lists its six KMP-only keys in `scripts/kmp_only_base_strings.xml`; `scripts/kmp_translations.json` records explicit null entries for every locale and contains no translations.

Keep the source-revision headers in imported locale files and the attribution notice when updating or redistributing translations. They record the original contributors and license.

Existing catalogs use non-breaking spaces after spaced `/`, `·` and `-` separators and between numeric values and measurement symbols such as `dB`, `ms`, `Hz` and file-size units. Preserve this spacing, placeholders and command syntax when revising translations in Weblate.

## Pruning unused strings

`python3 scripts/find_unused_strings.py` lists unreferenced base keys. With `--apply`, it removes them from every catalog without rewriting the remaining bytes. Any literal mention anywhere protects a key. A literal dynamic prefix such as `"settings_" + name` protects all matching keys. The script never rewrites source code.
