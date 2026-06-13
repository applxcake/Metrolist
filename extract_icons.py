#!/usr/bin/env python3
"""Extract all unique Material Design icon references from Kotlin files."""

import os
import re
import sys

PROJECT_ROOT = os.path.dirname(os.path.abspath(__file__))

# Matches patterns like:
#   Icons.Filled.Home           -> style=Filled, name=Home
#   Icons.Outlined.Album         -> style=Outlined, name=Album
#   Icons.AutoMirrored.Filled.ArrowBack  -> style=AutoMirrored.Filled, name=ArrowBack
#   Icons.Default.Pause          -> style=Default, name=Pause

all_icons = set()
icon_counts = {}
files_per_icon = {}

for root, dirs, files in os.walk(PROJECT_ROOT):
    # Skip .git and build directories
    if ".git" in root or "/build/" in root or root.endswith("/build"):
        continue

    for file in files:
        if not file.endswith(".kt"):
            continue

        filepath = os.path.join(root, file)
        relpath = os.path.relpath(filepath, PROJECT_ROOT)
        try:
            with open(filepath, "r", encoding="utf-8") as f:
                content = f.read()
        except (UnicodeDecodeError, IOError):
            continue

        # Find all Icons.xxx.yyy or Icons.AutoMirrored.xxx.yyy patterns
        # We use a more flexible regex
        for match in re.finditer(r"Icons\.(\w+(?:\.\w+)?)\.(\w+)", content):
            style, name = match.group(1), match.group(2)
            key = (style, name)
            all_icons.add(key)
            icon_counts[key] = icon_counts.get(key, 0) + 1
            if key not in files_per_icon:
                files_per_icon[key] = set()
            files_per_icon[key].add(relpath)

# Print unique icons grouped by style
current_style = None
for style, name in sorted(all_icons):
    count = icon_counts[(style, name)]
    files_list = sorted(files_per_icon[(style, name)])
    if style != current_style:
        print(f"\n--- {style} ---")
        current_style = style
    print(f"  {name} (x{count})")

print(f"\n\nTotal unique icon references: {len(all_icons)}", file=sys.stderr)

# Print all unique icon names (without style) for SVG fetching
print("\n\n=== All unique icon names ===")
unique_names = set(name for _, name in all_icons)
for name in sorted(unique_names):
    print(name)
