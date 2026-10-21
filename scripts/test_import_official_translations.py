#!/usr/bin/env python3
"""Check KMP translation generation without an official-app checkout."""

import re
import xml.etree.ElementTree as ElementTree

from import_official_translations import (
    KMP_ONLY_BASE_STRINGS,
    KMP_TRANSLATIONS,
    TARGET_DEFAULT,
    TARGET_RESOURCES,
    encode_android_compose_escapes,
    normalize_android_escapes,
    render_locale,
    resource_map,
    SOURCE_TRANSLATION_CORRECTIONS,
    target_values_directory,
)


def main() -> None:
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
                assert item.text == encode_android_compose_escapes(translations[index])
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
