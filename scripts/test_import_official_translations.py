#!/usr/bin/env python3
"""Check KMP translation generation without an official-app checkout."""

import copy
import re
import xml.etree.ElementTree as ElementTree
from unittest.mock import patch

from import_official_translations import (
    KMP_ONLY_BASE_STRINGS,
    KMP_TRANSLATIONS,
    RENAMED_RESOURCES,
    TARGET_DEFAULT,
    TARGET_RESOURCES,
    encode_android_compose_escapes,
    normalize_android_escapes,
    non_breaking_spacing,
    render_locale,
    resource_map,
    SOURCE_TRANSLATION_CORRECTIONS,
    target_values_directory,
    validate_renames,
)


def main() -> None:
    spacing_cases = {
        "Play / pause · title - artist": "Play /\u00a0pause ·\u00a0title -\u00a0artist",
        "%1$s ms · %2$d Hz / %3$s MB": "%1$s\u00a0ms ·\u00a0%2$d\u00a0Hz /\u00a0%3$s\u00a0MB",
        "-14 dB, 20 MB, %1$.2f kbps": "-14\u00a0dB, 20\u00a0MB, %1$.2f\u00a0kbps",
        "https://host/path -14 %1$s model %2$d tracks": "https://host/path -14 %1$s model %2$d tracks",
        "10 o posterior, 100 ko, 4.0 s'actualitza": "10 o posterior, 100 ko, 4.0 s'actualitza",
        "line\nnext\tms": "line\nnext\tms",
    }
    for original, expected in spacing_cases.items():
        assert non_breaking_spacing(original) == expected
        assert non_breaking_spacing(expected) == expected
    assert non_breaking_spacing("%1$d كيلوبت/ث", "bitrate_value") == "%1$d\u00a0كيلوبت/ث"
    assert non_breaking_spacing("%1$s дБ", "loudness_value") == "%1$s\u00a0дБ"
    assert non_breaking_spacing("%1$s (%2$d kbit/s)", "video_stats_codec_bitrate_value") == "%1$s (%2$d\u00a0kbit/s)"
    assert target_values_directory("values-hin") == "values-b+hi+Latn"
    assert "values-b+hi+Latn" in KMP_TRANSLATIONS["translations"]
    assert "values-hin" not in KMP_TRANSLATIONS["translations"]
    assert normalize_android_escapes(r"You're \"quoted\" \\still") == 'You\'re "quoted" \\still'
    assert normalize_android_escapes("Progress: %1$d%%") == "Progress: %1$d%"
    assert encode_android_compose_escapes("Jump to 10%") == r"Jump to 10\u0025"
    assert encode_android_compose_escapes("Value: %1$.2f") == "Value: %1$.2f"
    literal_backslash = "literal \\n, then a real newline\nnext"
    encoded_backslash = r"literal \\n, then a real newline\nnext"
    assert encode_android_compose_escapes(literal_backslash) == encoded_backslash
    assert normalize_android_escapes(encoded_backslash) == literal_backslash
    try:
        encode_android_compose_escapes("Progress: %1$d%")
    except ValueError:
        pass
    else:
        raise AssertionError("A formatted literal percent must use a separate indexed argument")
    assert (
        SOURCE_TRANSLATION_CORRECTIONS[("persistent_queue_desc", "Recupera la última cua de reproducció quan reinicieu l'aplicació")]
        == "Recupera la última cua de reproducció quan reinicieu l’aplicació"
    )
    base, resources = resource_map(TARGET_DEFAULT)
    _, kmp_only = resource_map(KMP_ONLY_BASE_STRINGS)
    renamed_source = {
        source_name: copy.deepcopy(resources[target_name])
        for source_name, target_name in RENAMED_RESOURCES.items()
    }
    renamed_source["music_player"].text = "Music Player"
    validate_renames(renamed_source, resources)
    for name, wording in (
        ("widget_music_player", "Music player and recorder"),
        ("appearance_title", "Changed appearance"),
    ):
        changed_target = copy.deepcopy(resources)
        changed_target[name].text = wording
        try:
            validate_renames(renamed_source, changed_target)
        except ValueError:
            pass
        else:
            raise AssertionError(f"An unreviewed renamed resource must fail: {name}")
    changed_target = copy.deepcopy(resources)
    changed_target["widget_music_player"].set("formatted", "false")
    try:
        validate_renames(renamed_source, changed_target)
    except ValueError:
        pass
    else:
        raise AssertionError("Reviewed wording must not bypass resource structure checks")
    renamed_source["music_player"].text = "Different player"
    try:
        validate_renames(renamed_source, resources)
    except ValueError:
        pass
    else:
        raise AssertionError("An unreviewed source wording must fail")
    names = KMP_TRANSLATIONS["resources"]
    assert {"song_cache_location_custom", "song_cache_location_custom_desc"}.issubset(kmp_only)
    assert set(kmp_only).issubset(names)
    existing = {"app_name": resources["app_name"]}
    for path in TARGET_RESOURCES.glob("values-*/strings.xml"):
        _, locale_resources = resource_map(path)
        assert locale_resources.keys() <= resources.keys(), f"Orphaned resource keys in {path}"
        rendered, imported, count = render_locale({}, base, set(), "test", existing, path.parent.name)
        translated = ElementTree.fromstring(rendered)
        translations = KMP_TRANSLATIONS["translations"][path.parent.name]
        expected_imports = 0 if translations is None else sum(translation is not None for translation in translations)
        assert imported == expected_imports
        assert count == len(existing) + expected_imports
        assert translated.find("./string[@name='app_name']").text == existing["app_name"].text
        for index, name in enumerate(names):
            item = translated.find(f"./string[@name='{name}']")
            if translations is None or translations[index] is None:
                assert item is None
            else:
                expected = SOURCE_TRANSLATION_CORRECTIONS.get(
                    (path.parent.name, name, translations[index]),
                    SOURCE_TRANSLATION_CORRECTIONS.get((name, translations[index]), translations[index]),
                )
                assert item.text == encode_android_compose_escapes(non_breaking_spacing(expected, name))
                assert sorted(re.findall(r"%\d+\$[dsf]", translations[index])) == sorted(
                    re.findall(r"%\d+\$[dsf]", resources[name].text)
                ), f"Format arguments changed in {path.parent.name}/{name}"

    kmp_only_locale = "values-da"
    rendered, imported, count = render_locale({}, base, set(), "test", {}, kmp_only_locale)
    translated = ElementTree.fromstring(rendered)
    translated_count = sum(translation is not None for translation in KMP_TRANSLATIONS["translations"][kmp_only_locale])
    assert imported == translated_count
    assert count == translated_count
    assert translated.find("./string[@name='lyrics_timing_unsynced']").text == encode_android_compose_escapes(
        KMP_TRANSLATIONS["translations"][kmp_only_locale][0]
    )
    assert translated.find("./string[@name='song_cache_location_custom']").text == "Brugerdefineret mappe"
    assert translated.find("./string[@name='song_cache_location_custom_desc']").text == (
        "Brugerdefineret mappe valgt via Storage Access Framework"
    )

    escaped = ElementTree.Element("string", {"name": "app_name"})
    escaped.text = r"Metrolist\'s \"music\" on line one\nliteral \\n"
    upstream = ElementTree.Element("string", {"name": "app_name"})
    upstream.text = "Unrelated upstream replacement"
    rendered, _, _ = render_locale(
        {"app_name": upstream},
        base,
        {"app_name"},
        "test",
        {"app_name": escaped},
        "values-ar",
    )
    assert (
        ElementTree.fromstring(rendered).find("./string[@name='app_name']").text
        == r"Metrolist\u0027s \u0022music\u0022 on line one\nliteral \\n"
    )

    corrections = {
        ("retry", "Shared wording"): "Global correction",
        ("values-fr", "retry", "Shared wording"): "French correction",
        ("values-fr", "song_count", "%1$d sample"): "%1$d chanson",
        ("values-fr", "song_count", "%1$d samples"): "%1$d chansons",
    }
    correction_inputs = ElementTree.fromstring(
        '<resources><string name="retry">Shared wording</string>'
        '<plurals name="song_count"><item quantity="one">%1$d sample</item>'
        '<item quantity="other">%1$d samples</item></plurals></resources>'
    )
    with patch.dict(SOURCE_TRANSLATION_CORRECTIONS, corrections):
        for locale, expected_retry, expected_plural in (
            ("values-fr", "French correction", ["%1$d chanson", "%1$d chansons"]),
            ("values-it", "Global correction", ["%1$d sample", "%1$d samples"]),
        ):
            rendered, _, _ = render_locale(
                {},
                base,
                set(),
                "test",
                {element.get("name"): element for element in correction_inputs},
                locale,
            )
            corrected = ElementTree.fromstring(rendered)
            assert corrected.find("./string[@name='retry']").text == expected_retry
            assert [item.text for item in corrected.find("./plurals[@name='song_count']")] == expected_plural
    spacing_inputs = ElementTree.fromstring(
        '<resources><string name="loudness_value">%1$s дБ</string>'
        '<plurals name="seconds"><item quantity="other">%1$d секунд</item></plurals>'
        '<string name="shortcut_play_pause">Lire / <b>pause</b> · reprendre</string></resources>'
    )
    rendered, _, _ = render_locale(
        {}, base, set(), "test", {element.get("name"): element for element in spacing_inputs}, "values-fr",
    )
    spaced = ElementTree.fromstring(rendered)
    assert spaced.find("./string[@name='loudness_value']").text == "%1$s\u00a0дБ"
    assert spaced.find("./plurals[@name='seconds']/item").text == "%1$d\u00a0секунд"
    shortcut = spaced.find("./string[@name='shortcut_play_pause']")
    assert shortcut.text == "Lire /\u00a0"
    assert shortcut.find("b").text == "pause"
    assert shortcut.find("b").tail == " ·\u00a0reprendre"
    assert spacing_inputs.find("./string").text == "%1$s дБ"
    assert correction_inputs.find("./string").text == "Shared wording"
    assert correction_inputs.find("./plurals/item").text == "%1$d sample"

    progress = ElementTree.Element("string", {"name": "downloading_percent"})
    progress.text = "Stahování: %1$d%"
    rendered, _, _ = render_locale(
        {},
        base,
        set(),
        "test",
        {"downloading_percent": progress},
        "values-cs",
    )
    assert (
        ElementTree.fromstring(rendered).find("./string[@name='downloading_percent']").text
        == "Stahování: %1$d%2$s"
    )

    _, imported, count = render_locale({}, base, set(), "test", {}, "values-unbundled")
    assert (imported, count) == (0, 0)
    try:
        render_locale({}, base, set(), "test", existing, "values-unbundled")
    except KeyError:
        pass
    else:
        raise AssertionError("A missing translation row must fail")
    print("KMP translation generation checks passed")


if __name__ == "__main__":
    main()
