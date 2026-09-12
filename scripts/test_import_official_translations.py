#!/usr/bin/env python3
"""Check KMP translation generation without an official-app checkout."""

import xml.etree.ElementTree as ElementTree

from import_official_translations import (
    KMP_TRANSLATIONS,
    TARGET_DEFAULT,
    TARGET_RESOURCES,
    render_locale,
    resource_map,
)


def main() -> None:
    base, resources = resource_map(TARGET_DEFAULT)
    existing = {"app_name": resources["app_name"]}
    names = KMP_TRANSLATIONS["resources"]
    for path in TARGET_RESOURCES.glob("values-*/strings.xml"):
        rendered, imported, count = render_locale({}, base, set(), "test", existing, path.parent.name)
        translated = ElementTree.fromstring(rendered)
        assert imported == 0, "KMP strings must not count as official translations"
        assert count == len(names) + len(existing)
        assert translated.find("./string[@name='app_name']").text == existing["app_name"].text
        texts = KMP_TRANSLATIONS["translations"][path.parent.name]
        for index, name in enumerate(names):
            expected = resources[name].text if texts is None else texts[index]
            assert translated.find(f"./string[@name='{name}']").text == expected

    _, imported, count = render_locale({}, base, set(), "test", {}, "values-unbundled")
    assert (imported, count) == (0, 0)
    try:
        render_locale({}, base, set(), "test", existing, "values-unbundled")
    except KeyError:
        pass
    else:
        raise AssertionError("A missing translation must fail instead of using the base language")
    print("KMP translation generation checks passed")


if __name__ == "__main__":
    main()
