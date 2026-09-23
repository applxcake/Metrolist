#!/usr/bin/env python3
"""Fail early on escapes that Compose desktop renders literally."""
from pathlib import Path
import sys
from xml.etree import ElementTree


def invalid_escapes(resources):
    files = sorted(resources.glob("values*/strings.xml"))
    if not files:
        raise FileNotFoundError(f"No Compose string resources in {resources}")
    for path in files:
        for element in ElementTree.parse(path).iter():
            if element.tag not in ("string", "item"):
                continue
            text = "".join(element.itertext())
            if "\\'" in text or "%%" in text:
                yield f"{path}: {element.get('name', element.get('quantity'))}: Android-only escape"


if __name__ == "__main__":
    directory = Path(__file__).resolve().parents[1] / "shared/src/commonMain/composeResources"
    errors = list(invalid_escapes(directory))
    for error in errors:
        print(error, file=sys.stderr)
    sys.exit(bool(errors))
