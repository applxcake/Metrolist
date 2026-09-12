# Translation Attribution

The shared translations in `shared/src/commonMain/composeResources/values-*` include strings partially imported from the
[official Metrolist Android app](https://github.com/MetrolistGroup/Metrolist) at revision
[`6ee482cbe3a076092436a3cb1b53571ffead3097`](https://github.com/MetrolistGroup/Metrolist/tree/6ee482cbe3a076092436a3cb1b53571ffead3097/app/src/main/res).
They are distributed under Metrolist's GPL-3.0 license.

Translation credit belongs to the Metrolist and InnerTune localization communities. The
authoritative per-language and per-string contributor records remain in the
[Metrolist Weblate project](https://hosted.weblate.org/projects/metrolist/) and the
[official resource history](https://github.com/MetrolistGroup/Metrolist/commits/6ee482cbe3a076092436a3cb1b53571ffead3097/app/src/main/res).

Direct contributors recorded in the official Metrolist translation-file history at the
time of import include Alessio Attilio, Ameen, davbrasan, Dimitrys_AF, Draken, 𝗛𝗼𝗹𝗶, kevin0712, Lucas,
LucasMZ, MetalDroid, Michael Moroni, Mo Agamy, Mohamad Obeid, Mohammad Obeid,
Mostafa Al Agamy, Ramazan Sancar, xamax-code, and zhabafrog. Name variants in Git history
have been consolidated in this list; the linked history preserves the original authorship.

Each imported resource file carries a source revision and a link back to this notice.
Do not remove those headers or this attribution when updating or redistributing the
translations.

KMP-specific translations are maintained in `scripts/kmp_translations.json` and merged by
`python3 scripts/import_official_translations.py`; do not hand-edit the generated locale files.
Its resource order defines each translation row. An explicit `null` row references the base
catalog, keeping English text solely in `values/strings.xml`; missing locales are errors.
These additional translations are project contributions, not part of the upstream import.
