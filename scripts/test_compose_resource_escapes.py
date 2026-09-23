#!/usr/bin/env python3
"""Regression for the fast translation preflight."""
from pathlib import Path
from tempfile import TemporaryDirectory
from check_compose_resource_escapes import invalid_escapes

with TemporaryDirectory() as directory:
    resources = Path(directory)
    italian = resources / "values-it"
    italian.mkdir()
    file = italian / "strings.xml"
    file.write_text('<resources><string name="label">l\\\'album</string></resources>')
    assert list(invalid_escapes(resources)) == [f"{file}: label: Android-only escape"]
    file.write_text('<resources><string name="label">l\'album</string></resources>')
    assert not list(invalid_escapes(resources))

print("Compose resource escape checks passed")
