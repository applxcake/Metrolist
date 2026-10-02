#!/usr/bin/env python3
"""Collect AGP's declared APK outputs, keeping a legacy-compatible universal name."""

import argparse
import json
import re
import shutil
from pathlib import Path

ABIS = {"arm64-v8a", "armeabi-v7a", "x86", "x86_64"}


def collect(apk_dir: Path, destination: Path, version: str, variant: str) -> None:
    if variant not in {"debug", "release"} or not re.fullmatch(r"\d+\.\d+\.\d+(?:-[ab]\d+)?", version):
        raise ValueError("Invalid Android variant or version")
    metadata = json.loads((apk_dir / "output-metadata.json").read_text())
    if metadata["variantName"] != variant:
        raise ValueError("APK variant does not match the requested build")
    outputs = {}
    for element in metadata["elements"]:
        filters = element["filters"]
        if filters and (len(filters) != 1 or filters[0]["filterType"] != "ABI"):
            raise ValueError("Unexpected APK filters")
        abi = filters[0]["value"] if filters else "universal"
        if abi in outputs or element["versionName"] != version:
            raise ValueError("Duplicate APK ABI or mismatched version")
        source = (apk_dir / element["outputFile"]).resolve()
        if source.parent != apk_dir.resolve() or source.suffix != ".apk" or not source.is_file():
            raise ValueError("Invalid or missing APK output")
        outputs[abi] = source
    expected = ABIS | {"universal"} if variant == "release" else {"universal"}
    if set(outputs) != expected:
        raise ValueError(f"Expected APKs for {sorted(expected)}, got {sorted(outputs)}")
    destination.mkdir(parents=True, exist_ok=True)
    for abi, source in outputs.items():
        if variant == "debug":
            name = f"metrolist-android-{version}-debug.apk"
        elif abi == "universal":
            # Existing installed updaters recognize this name even with multiple APK assets.
            name = "Metrolist-KMP.apk"
        else:
            name = f"metrolist-android-{version}-{abi}.apk"
        shutil.copyfile(source, destination / name)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("apk_dir", type=Path)
    parser.add_argument("destination", type=Path)
    parser.add_argument("version")
    parser.add_argument("variant", choices=("debug", "release"))
    args = parser.parse_args()
    collect(args.apk_dir, args.destination, args.version, args.variant)
