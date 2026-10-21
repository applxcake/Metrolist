# Strings and translations

## One catalog, two consumers

Every user-facing string lives in `shared/src/commonMain/composeResources/values*/strings.xml`. Add English only to `values/strings.xml`. Locale files are generated or come from Weblate, so do not hand-edit them.

- Desktop and shared Compose code use `Res.string.<key>` from `com.metrolist.shared.generated.resources`.
- Android does **not** compile the whole catalog as Android resources. `:androidApp:generateAndroidStrings` scans `androidApp/src` (excluding tests) and `shared/src/androidMain` for `R.string.x`, `R.plurals.x`, `@string/x` and `@plurals/x`. It then writes only those keys, for every locale, into a generated resource directory. A referenced key missing from the base catalog fails the build.
- Android's bundled language list (`BuildConfig.BUNDLED_LANGUAGE_TAGS`) is derived from the `values-*` directories at configuration time. Adding a locale directory is enough. Never hardcode a language list.

Hinglish uses `values-b+hi+Latn` (`hi-Latn`), so Compose selects Hindi plural rules and Latin-script translations. The former `hin` app-language selection is read as `hi-Latn`, including restored settings; Android also migrates its cached locale tag before wrapping a context. Translation imports map the upstream `values-hin` directory to this script-qualified catalog.

`:shared:prepareComposeResourceAliases` copies the catalog for Compose and generates `values-id` from `values-in` (Indonesian) and `values-he` from `values-iw` (Hebrew). Compose matches locale qualifiers literally: desktop, iOS and newer Android versions use the modern codes, while older Android versions use the legacy codes. Both aliases are bundled from the same source translations; keep editing and importing only the original catalog directories.

## Escapes

Compose desktop renders Android-only escapes literally. Use a plain `'` instead of `\'`, and a single `%` where Android would want `%%`. `scripts/check_compose_resource_escapes.py` enforces this in every CI workflow. A small set of percent-format keys is handled specially by the import script (`CROSS_PLATFORM_PERCENT_RESOURCES`).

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

`scripts/test_import_official_translations.py` covers the generator without an official-app checkout, and it runs in iOS CI.

## Pruning unused strings

`python3 scripts/find_unused_strings.py` lists unreferenced base keys, and `--apply` removes them from every catalog while preserving each file's bytes. It is deliberately conservative. Any literal mention anywhere protects a key, and so does a literal dynamic prefix (for example, `"settings_" + name`) for all matching keys. It never rewrites sources.
