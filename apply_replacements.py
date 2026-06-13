#!/usr/bin/env python3
"""
Replace all Material Design icon references with MetrolistIcons.
Steps:
1. Remove all imports from androidx.compose.material.icons
2. Add import for MetrolistIcons
3. Replace Icons.Xxx.Yyy with MetrolistIcons.Xxx.Yyy
4. Remove material-icons dependencies from build files
"""

import os
import re
import sys

PROJECT_ROOT = os.path.dirname(os.path.abspath(__file__))

# Files/directories to skip
SKIP_DIRS = {
    ".git",
    "build",
    ".gradle",
    "buildSrc",
    "metroproto",
    "icon_categories.json",
    "extract_icons.py",
    "generate_icons.py",
}
SKIP_FILES = {"MetrolistIcons.kt"}

# Collect all Kotlin files
kt_files = []
for root, dirs, files in os.walk(PROJECT_ROOT):
    # Skip excluded directories
    dirs[:] = [d for d in dirs if d not in SKIP_DIRS]
    if any(skip in root for skip in SKIP_DIRS):
        continue

    for file in files:
        if file.endswith(".kt") and file not in SKIP_FILES:
            kt_files.append(os.path.join(root, file))

print(f"Found {len(kt_files)} Kotlin files to process")

# Track changes
files_modified = 0
icon_replacements = 0
imports_removed = 0

# Replacement patterns for each style
# We need to handle both:
#   import androidx.compose.material.icons.{style}.{IconName}
#   Icons.{Style}.{iconName}
# And also:
#   import androidx.compose.material.icons.automirrored.{style}.{IconName}
#   Icons.AutoMirrored.{Style}.{iconName}

for filepath in kt_files:
    relpath = os.path.relpath(filepath, PROJECT_ROOT)

    with open(filepath, "r", encoding="utf-8") as f:
        content = f.read()

    original = content

    # 1. Remove all material icon imports
    # Pattern: import androidx.compose.material.icons... (any depth)
    content = re.sub(
        r"import androidx\.compose\.material\.icons\.[^\n]+\n?", "", content
    )

    new_imports_removed = len(original) - len(content)
    if new_imports_removed > 0:
        imports_removed += 1

    # 2. Add MetrolistIcons import (after the last remaining import or at the top)
    content = re.sub(
        r"^import ",
        "import com.metrolist.shared.ui.icons.MetrolistIcons\nimport ",
        content,
        count=1,
    )

    # 3. Replace Icons.Xxx.Yyy with MetrolistIcons.Xxx.Yyy
    # This handles Icons.Filled.Home, Icons.Outlined.Album, Icons.AutoMirrored.Filled.ArrowBack, etc.
    content = re.sub(r"Icons\.(\w+(?:\.\w+)?)\.(\w+)", r"MetrolistIcons.\1.\2", content)

    if content != original:
        files_modified += 1
        with open(filepath, "w", encoding="utf-8") as f:
            f.write(content)
        print(f"  Modified: {relpath}")

print(f"\nFiles modified: {files_modified}")
print(f"Files with icon references: {imports_removed}")

# Now update build files to remove the dependency
print("\nUpdating build files...")

# libs.versions.toml - remove the material-icons lines
build_files = {
    "libs.versions.toml": [
        (r"^material-icons-extended = .*\n", ""),
    ],
    "androidApp/build.gradle.kts": [
        (r"\n\s*implementation\(libs\.material\.icons\.extended\)\n", "\n"),
    ],
    "desktopApp/build.gradle.kts": [
        (r"\n\s*implementation\(libs\.material\.icons\.extended\)\n", "\n"),
    ],
}

for bf, patterns in build_files.items():
    bf_path = (
        os.path.join(PROJECT_ROOT, bf.split("/")[0], *bf.split("/")[1:])
        if "/" in bf
        else os.path.join(PROJECT_ROOT, bf)
    )

    # Find the file
    for root, dirs, files in os.walk(PROJECT_ROOT):
        if bf in files:
            bf_path = os.path.join(root, bf)
            break

    if not os.path.exists(bf_path):
        print(f"  Skipping {bf} - not found")
        continue

    with open(bf_path, "r", encoding="utf-8") as f:
        content = f.read()

    original = content
    for pattern, replacement in patterns:
        content = re.sub(pattern, replacement, content, flags=re.MULTILINE)

    if content != original:
        with open(bf_path, "w", encoding="utf-8") as f:
            f.write(content)
        print(f"  Updated: {bf_path}")
    else:
        print(f"  No changes needed: {bf_path}")

print("\nDone! Now build the project to verify.")
