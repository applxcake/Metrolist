#!/usr/bin/env python3
"""Add missing MetrolistIcons import to files that use it."""

import os
import re
import sys

PROJECT_ROOT = os.path.dirname(os.path.abspath(__file__))
SKIP_DIRS = {".git", "build", ".gradle", "buildSrc", "metroproto"}

FIXED = 0
ALREADY_OK = 0

for root, dirs, files in os.walk(PROJECT_ROOT):
    dirs[:] = [d for d in dirs if d not in SKIP_DIRS]
    if any(s in root for s in SKIP_DIRS):
        continue
    for file in files:
        if not file.endswith(".kt"):
            continue
        fpath = os.path.join(root, file)
        with open(fpath, "r", encoding="utf-8") as f:
            content = f.read()

        # Check if file uses MetrolistIcons
        if "MetrolistIcons." not in content:
            continue

        # Check if it already has the import
        if "import com.metrolist.shared.ui.icons.MetrolistIcons" in content:
            ALREADY_OK += 1
            continue

        # Check if it already has a wildcard import for the package
        if (
            "import com.metrolist.shared.ui.icons.*" in content
            or "import com.metrolist.shared.ui.icons.MetrolistIcons" in content
        ):
            ALREADY_OK += 1
            continue

        # Find the package line and add import after it
        package_match = re.search(r"^package\s+[\w.]+", content, re.MULTILINE)

        # Also check if there are existing imports
        import_match = re.search(r"^import\s+", content, re.MULTILINE)

        if import_match:
            # Insert before the first import
            insertion_point = import_match.start()
            content = (
                content[:insertion_point]
                + "import com.metrolist.shared.ui.icons.MetrolistIcons\n"
                + content[insertion_point:]
            )
        elif package_match:
            # Insert after the package line
            pkg_end = package_match.end()
            content = (
                content[:pkg_end]
                + "\n\nimport com.metrolist.shared.ui.icons.MetrolistIcons"
                + content[pkg_end:]
            )
        else:
            # Insert at the very top
            content = (
                "import com.metrolist.shared.ui.icons.MetrolistIcons\n\n" + content
            )

        with open(fpath, "w", encoding="utf-8") as f:
            f.write(content)
        FIXED += 1
        print(f"  Fixed: {os.path.relpath(fpath, PROJECT_ROOT)}")

print(f"\nFixed: {FIXED} files")
print(f"Already OK: {ALREADY_OK} files")
