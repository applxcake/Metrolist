#!/usr/bin/env python3
"""Import compatible Android translations from the official Metrolist app."""

from __future__ import annotations

import argparse
import copy
import json
import re
import subprocess
import xml.etree.ElementTree as ElementTree
from collections.abc import Callable
from pathlib import Path


ElementTree.register_namespace("tools", "http://schemas.android.com/tools")

ROOT = Path(__file__).resolve().parents[1]
TARGET_DEFAULT = ROOT / "shared/src/commonMain/composeResources/values/strings.xml"
TARGET_RESOURCES = TARGET_DEFAULT.parent.parent
KMP_ONLY_BASE_STRINGS = ROOT / "scripts/kmp_only_base_strings.xml"
ATTRIBUTION = ROOT / "docs/translation-attribution.md"
GENERATED_MARKER = "Imported from the official Metrolist Android translations."
KMP_TRANSLATIONS = json.loads((ROOT / "scripts/kmp_translations.json").read_text(encoding="utf-8"))

# These resources kept their meaning while their English wording changed slightly.
COMPATIBLE_CHANGED_RESOURCES = {
    "mood_and_genres": (
        "Mood and Genres",
        "Moods and genres",
    ),
}

CROSS_PLATFORM_PERCENT_RESOURCES = {
    "updates_download_progress",
    "downloading_percent",
    "lastfm_scrobble_percentage",
}

# These KMP resources replaced official-app keys without changing their English text.
RENAMED_RESOURCES = {
    "music_player": "widget_music_player",
    "appearance": "appearance_title",
    "theme": "appearance_theme",
    "player": "appearance_player",
    "left": "lyrics_text_position_left",
    "center": "lyrics_text_position_center",
    "right": "lyrics_text_position_right",
    "size_used": "settings_storage_used",
    "default_": "ai_deepl_formality_default",
    "misc": "appearance_misc",
    "default_open_tab": "appearance_default_open_tab",
    "content": "settings_content_title",
    "login_failed": "scrobble_login_failed",
    "system_default": "app_font_system",
    "player_and_audio": "player_settings_title",
    "privacy": "privacy_settings_title",
    "filter_albums": "albums",
    "filter_artists": "artists",
    "filter_liked": "liked",
    "sort_by_artist": "artist",
}

INDEXED_FORMAT_RENAMES = {"size_used"}

# Reviewed corrections for source wording and resource escaping.
SOURCE_TRANSLATION_CORRECTIONS = {
    ("retry", "Toisto"): "Yritä uudelleen",
    ("updates_download_progress", "Stahování aktualizace: %1$d"): "Stahování aktualizace: %1$d%",
    ("remove_from_library", "లైబ్రరీకి అన్నీ జోడించండి"): "లైబ్రరీ నుండి తీసివేయండి",
    ("persistent_queue_desc", "Recupera la última cua de reproducció quan reinicieu l'aplicació"):
        "Recupera la última cua de reproducció quan reinicieu l’aplicació",
    ("auto_skip_next_on_error_desc", "Assegura't una expreiència de reproducció continua"):
        "Assegura’t una expreiència de reproducció continua",
}


def normalize_android_escapes(value: str) -> str:
    """Decode one layer of Android/Compose resource escapes."""
    result: list[str] = []
    index = 0
    while index < len(value):
        if value[index] != "\\" or index + 1 >= len(value):
            result.append(value[index])
            index += 1
            continue
        escaped = value[index + 1]
        if escaped == "u" and re.fullmatch(r"[0-9a-fA-F]{4}", value[index + 2:index + 6]):
            result.append(chr(int(value[index + 2:index + 6], 16)))
            index += 6
        elif escaped in {"n", "r", "t", "\\", "'", '"'}:
            result.append({"n": "\n", "r": "\r", "t": "\t", "\\": "\\", "'": "'", '"': '"'}[escaped])
            index += 2
        else:
            result.append("\\")
            index += 1
    return "".join(result).replace("%%", "%")


def encode_android_compose_escapes(value: str) -> str:
    """Encode semantic text for identical Android and Compose output."""
    value = (
        value.replace("\\", "\\\\")
        .replace("\n", r"\n")
        .replace("\r", r"\r")
        .replace("\t", r"\t")
        .replace("'", r"\u0027")
        .replace('"', r"\u0022")
    )
    indexed_format = r"\d+\$[-#+ 0,(<]*\d*(?:\.\d+)?[a-zA-Z]"
    literal_percent = rf"%(?!{indexed_format})"
    if re.search(rf"%{indexed_format}", value) and re.search(literal_percent, value):
        raise ValueError("Formatted resources must represent literal percent signs as indexed string arguments")
    return re.sub(literal_percent, lambda _: r"\u0025", value)


def transform_text_tree(element: ElementTree.Element, transform: Callable[[str], str]) -> None:
    element.text = transform(element.text or "") or None
    for child in element:
        transform_text_tree(child, transform)
        child.tail = transform(child.tail or "") or None


def transform_element(element: ElementTree.Element, transform: Callable[[str], str]) -> None:
    element.tail = None
    if element.tag == "plurals":
        element.text = None
        for child in element:
            transform_text_tree(child, transform)
            child.tail = None
    else:
        transform_text_tree(element, transform)
        element.tail = None


def normalize_element(element: ElementTree.Element) -> None:
    transform_element(element, normalize_android_escapes)


def encode_element(element: ElementTree.Element) -> None:
    transform_element(element, encode_android_compose_escapes)


def normalized_copy(element: ElementTree.Element) -> ElementTree.Element:
    normalized = copy.deepcopy(element)
    normalize_element(normalized)
    return normalized


def rewrite_cross_platform_percent(name: str, element: ElementTree.Element) -> None:
    if name not in CROSS_PLATFORM_PERCENT_RESOURCES:
        return
    element.text = re.sub(r"%(?!\d+\$[ds])", "%2$s", element.text or "") or None
    element.tail = re.sub(r"%(?!\d+\$[ds])", "%2$s", element.tail or "") or None
    for child in element:
        rewrite_cross_platform_percent(name, child)


def resource_map(path: Path) -> tuple[ElementTree.Element, dict[str, ElementTree.Element]]:
    root = ElementTree.parse(path).getroot()
    resources: dict[str, ElementTree.Element] = {}
    for element in root:
        name = element.attrib.get("name")
        if not name:
            continue
        if name in resources:
            raise ValueError(f"Duplicate resource {name!r} in {path}")
        resources[name] = element
    return root, resources


def signature(element: ElementTree.Element) -> tuple[object, ...]:
    attributes = tuple(
        sorted(
            (name, value)
            for name, value in element.attrib.items()
            if name not in {"name", "translatable"}
        )
    )
    children = tuple((normalize_android_escapes(child.tail or ""), signature(child)) for child in element)
    return element.tag, attributes, normalize_android_escapes(element.text or ""), children


def decoded_text(element: ElementTree.Element) -> str:
    return "".join(normalize_android_escapes(part) for part in element.itertext()).strip()


def text(element: ElementTree.Element) -> str:
    return "".join(element.itertext()).strip()


def source_revision(source_root: Path) -> str:
    try:
        return subprocess.run(
            ["git", "rev-parse", "HEAD"],
            cwd=source_root,
            check=True,
            capture_output=True,
            text=True,
        ).stdout.strip()
    except (FileNotFoundError, subprocess.CalledProcessError):
        return "unknown revision"


def target_values_directory(source_directory: str) -> str:
    if source_directory == "values-hin":
        return "values-b+hi+Latn"
    if not source_directory.startswith("values-b+"):
        return source_directory
    qualifiers = source_directory.removeprefix("values-b+").split("+")
    language = qualifiers[0]
    region = next(
        (
            qualifier
            for qualifier in qualifiers[1:]
            if len(qualifier) == 2 and qualifier.isupper()
        ),
        None,
    )
    return f"values-{language}" + (f"-r{region}" if region else "")


def compatible_direct_resources(
    source: dict[str, ElementTree.Element],
    target: dict[str, ElementTree.Element],
) -> set[str]:
    compatible = {
        name
        for name in source.keys() & target.keys()
        if signature(source[name]) == signature(target[name])
        and target[name].attrib.get("translatable") != "false"
    }
    for name, (expected_source, expected_target) in COMPATIBLE_CHANGED_RESOURCES.items():
        if decoded_text(source[name]) != expected_source or decoded_text(target[name]) != expected_target:
            raise ValueError(f"Review changed resource {name!r} before importing it")
        compatible.add(name)
    return compatible


def validate_renames(
    source: dict[str, ElementTree.Element],
    target: dict[str, ElementTree.Element],
) -> None:
    for source_name, target_name in RENAMED_RESOURCES.items():
        signatures_match = signature(source[source_name]) == signature(target[target_name])
        indexed_format_matches = (
            source_name in INDEXED_FORMAT_RENAMES
            and decoded_text(source[source_name]).replace("%s", "%1$s") == decoded_text(target[target_name])
        )
        if not signatures_match and not indexed_format_matches:
            raise ValueError(
                f"Resource rename {source_name!r} -> {target_name!r} no longer has matching content"
            )
        if target[target_name].attrib.get("translatable") == "false":
            raise ValueError(f"Renamed target {target_name!r} is not translatable")


def render_locale(
    locale_resources: dict[str, ElementTree.Element],
    target_root: ElementTree.Element,
    compatible_direct: set[str],
    revision: str,
    existing_resources: dict[str, ElementTree.Element],
    locale_directory: str,
    refresh_existing: bool = False,
    preserve_existing: bool | None = None,
) -> tuple[str, int, int]:
    if (locale_resources or existing_resources) and locale_directory not in KMP_TRANSLATIONS["translations"]:
        raise KeyError(f"Missing KMP translation row for {locale_directory}")
    translated_by_target: dict[str, ElementTree.Element] = {}
    for name in compatible_direct:
        if name in locale_resources:
            translated_by_target[name] = normalized_copy(locale_resources[name])
    for source_name, target_name in RENAMED_RESOURCES.items():
        if source_name in locale_resources and target_name not in translated_by_target:
            translated = normalized_copy(locale_resources[source_name])
            if source_name in INDEXED_FORMAT_RENAMES:
                translated.text = translated.text.replace("%s", "%1$s")
            translated_by_target[target_name] = translated

    preserving_existing = (bool(existing_resources) if preserve_existing is None else preserve_existing) and not refresh_existing
    names = KMP_TRANSLATIONS["resources"]
    translations = KMP_TRANSLATIONS["translations"].get(locale_directory)
    # Null entries deliberately add no English fallback to a foreign catalog.
    if translations is not None:
        for name, translation in zip(names, translations, strict=True):
            if translation is None:
                continue
            if not isinstance(translation, str) or not translation.strip():
                raise ValueError(f"Invalid KMP translation {locale_directory}/{name}")
            base = target_root.find(f"./string[@name='{name}']")
            if base is None:
                raise ValueError(f"Missing KMP base string {name!r}")
            translated = normalized_copy(base)
            translated.text = translation
            translated_by_target[name] = translated
    imported_count = sum(name not in existing_resources for name in translated_by_target) if preserving_existing else len(translated_by_target)

    output_root = ElementTree.Element("resources")
    for target_element in target_root:
        name = target_element.attrib.get("name")
        existing = existing_resources.get(name)
        if preserving_existing:
            translated = normalized_copy(existing) if existing is not None else translated_by_target.get(name)
        else:
            translated = translated_by_target.get(name)
            if translated is None and name not in KMP_TRANSLATIONS["resources"]:
                translated = normalized_copy(existing) if existing is not None else None
        if translated is None:
            continue
        translated = copy.deepcopy(translated)
        translated.text = SOURCE_TRANSLATION_CORRECTIONS.get((name, text(translated)), translated.text)
        rewrite_cross_platform_percent(name, translated)
        encode_element(translated)
        translated.attrib["name"] = name
        output_root.append(translated)

    ElementTree.indent(output_root, space="    ")
    body = ElementTree.tostring(
        output_root,
        encoding="unicode",
        short_empty_elements=False,
    )
    header = (
        '<?xml version="1.0" encoding="utf-8"?>\n'
        f"<!-- {GENERATED_MARKER} -->\n"
        f"<!-- Source revision: {revision} -->\n"
        "<!-- See docs/translation-attribution.md for credits and licensing. -->\n"
    )
    return header + body + "\n", imported_count, len(output_root)


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    default_source = ROOT.parent / "Metrolist"
    if not (default_source / "app/src/main/res/values/strings.xml").is_file():
        default_source = ROOT.parent.parent / "Metrolist"
    parser.add_argument(
        "--source",
        type=Path,
        default=default_source,
        help="path to the official Metrolist repository",
    )
    parser.add_argument(
        "--check",
        action="store_true",
        help="verify that committed locale files match the import",
    )
    parser.add_argument(
        "--refresh-existing",
        action="store_true",
        help="replace existing translations with values from the pinned official source",
    )
    args = parser.parse_args()

    source_root = args.source.resolve()
    source_default = source_root / "app/src/main/res/values/strings.xml"
    source_resources_root = source_default.parent.parent
    if not source_default.is_file():
        parser.error(f"official app resources not found at {source_default}")

    target_root, target_resources = resource_map(TARGET_DEFAULT)
    _, kmp_only_resources = resource_map(KMP_ONLY_BASE_STRINGS)
    for name, kmp_only in kmp_only_resources.items():
        target = target_resources.get(name)
        if target is None or signature(target) != signature(kmp_only):
            parser.error(
                f"{TARGET_DEFAULT.name} must contain canonical KMP-only resource {name!r} "
                f"from {KMP_ONLY_BASE_STRINGS.name}"
            )
    kmp_only_names = set(kmp_only_resources)
    if not kmp_only_names.issubset(KMP_TRANSLATIONS["resources"]):
        parser.error("Every KMP-only base string must have a translation input row")
    _, source_resources = resource_map(source_default)
    compatible_direct = compatible_direct_resources(source_resources, target_resources)
    validate_renames(source_resources, target_resources)
    revision = source_revision(source_root)
    if revision not in ATTRIBUTION.read_text(encoding="utf-8"):
        parser.error(
            f"source revision {revision} is not recorded in {ATTRIBUTION.name}; "
            "update the attribution before importing"
        )

    expected_paths: set[Path] = set()
    source_by_target: dict[Path, Path] = {}
    imported_resources = 0
    for source_path in sorted(source_resources_root.glob("values-*/strings.xml")):
        _, locale_resources = resource_map(source_path)
        target_path = TARGET_RESOURCES / target_values_directory(source_path.parent.name) / "strings.xml"
        target_exists = target_path.is_file()
        existing_resources = resource_map(target_path)[1] if target_exists else {}
        rendered, imported_count, total_count = render_locale(
            locale_resources,
            target_root,
            compatible_direct,
            revision,
            existing_resources,
            target_path.parent.name,
            refresh_existing=args.refresh_existing,
            preserve_existing=target_exists,
        )
        previous_source = source_by_target.get(target_path)
        if imported_count == 0 and previous_source is not None:
            continue
        if total_count == 0:
            continue
        if previous_source is not None:
            parser.error(
                f"locale directories {previous_source.parent.name} and "
                f"{source_path.parent.name} both map to {target_path.parent.name}"
            )
        if imported_count > 0:
            source_by_target[target_path] = source_path
        expected_paths.add(target_path)
        imported_resources += imported_count
        if args.check:
            if not target_path.is_file() or target_path.read_text(encoding="utf-8") != rendered:
                print(f"Out of date: {target_path.relative_to(ROOT)}")
                return 1
        else:
            target_path.parent.mkdir(parents=True, exist_ok=True)
            target_path.write_text(rendered, encoding="utf-8")

    for locale_directory, translations in KMP_TRANSLATIONS["translations"].items():
        if translations is None:
            continue
        target_path = TARGET_RESOURCES / locale_directory / "strings.xml"
        if target_path in expected_paths:
            continue
        target_exists = target_path.is_file()
        existing_resources = resource_map(target_path)[1] if target_exists else {}
        rendered, _, total_count = render_locale(
            {},
            target_root,
            set(),
            revision,
            existing_resources,
            locale_directory,
            refresh_existing=args.refresh_existing,
            preserve_existing=target_exists,
        )
        if total_count == 0:
            continue
        expected_paths.add(target_path)
        if args.check:
            if not target_path.is_file() or target_path.read_text(encoding="utf-8") != rendered:
                print(f"Out of date: {target_path.relative_to(ROOT)}")
                return 1
        else:
            target_path.parent.mkdir(parents=True, exist_ok=True)
            target_path.write_text(rendered, encoding="utf-8")

    for target_path in TARGET_RESOURCES.glob("values-*/strings.xml"):
        if target_path in expected_paths:
            continue
        existing = target_path.read_text(encoding="utf-8")
        if GENERATED_MARKER not in existing:
            continue
        if args.check:
            print(f"Stale generated locale: {target_path.relative_to(ROOT)}")
            return 1
        target_path.unlink()
        if not any(target_path.parent.iterdir()):
            target_path.parent.rmdir()

    action = "Verified" if args.check else "Imported"
    print(
        f"{action} {imported_resources} translated resources across "
        f"{len(expected_paths)} locales from {revision}."
    )
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
