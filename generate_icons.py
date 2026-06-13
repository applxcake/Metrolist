#!/usr/bin/env python3
"""
Generate custom ImageVector icons for all Material Design icons.
Splits output into style-based files for maintainability.
"""

import json
import os
import re
import sys
import time
import urllib.request
from xml.dom import minidom

PROJECT_ROOT = os.path.dirname(os.path.abspath(__file__))
ICONS_DIR = os.path.join(
    PROJECT_ROOT,
    "shared",
    "src",
    "commonMain",
    "kotlin",
    "com",
    "metrolist",
    "shared",
    "ui",
    "icons",
)

ICONS = {
    "Filled": [
        "Check",
        "Close",
        "DragIndicator",
        "Favorite",
        "FavoriteBorder",
        "Home",
        "LibraryMusic",
        "Menu",
        "MoreHoriz",
        "PlayArrow",
        "Podcasts",
        "Radio",
        "Search",
        "Settings",
        "Shuffle",
        "SkipNext",
        "Visibility",
        "VisibilityOff",
    ],
    "Outlined": [
        "AccountCircle",
        "AccountTree",
        "Adb",
        "AddAlert",
        "AddLink",
        "Album",
        "AutoAwesome",
        "Backup",
        "BarChart",
        "Bedtime",
        "Block",
        "Brightness4",
        "Cached",
        "ChevronRight",
        "Close",
        "CloudUpload",
        "ContentCopy",
        "DarkMode",
        "Delete",
        "DirectionsCar",
        "Download",
        "DragHandle",
        "Edit",
        "Equalizer",
        "Extension",
        "FastForward",
        "FavoriteBorder",
        "FormatAlignCenter",
        "Forum",
        "Fullscreen",
        "FullscreenExit",
        "GridView",
        "Group",
        "History",
        "Home",
        "Image",
        "Info",
        "InsertChart",
        "Key",
        "KeyboardArrowDown",
        "Language",
        "LibraryAdd",
        "LibraryAddCheck",
        "LibraryMusic",
        "LightMode",
        "Link",
        "Lyrics",
        "MoreVert",
        "MusicNote",
        "NewReleases",
        "NotificationsNone",
        "OfflinePin",
        "Palette",
        "PeopleOutline",
        "Person",
        "PlayArrow",
        "Podcasts",
        "Radio",
        "Refresh",
        "Repeat",
        "RepeatOne",
        "Replay",
        "Search",
        "Security",
        "Sensors",
        "Settings",
        "SettingsBackupRestore",
        "Share",
        "Shield",
        "Shuffle",
        "Star",
        "Storage",
        "Sync",
        "Translate",
        "Tune",
        "Update",
        "Upgrade",
        "VpnKey",
        "Warning",
    ],
    "Rounded": [
        "Favorite",
        "FavoriteBorder",
        "KeyboardArrowDown",
        "Lock",
        "LockOpen",
        "Mic",
        "MoreVert",
        "MusicNote",
        "Pause",
        "PlayArrow",
        "SkipNext",
        "SkipPrevious",
    ],
    "Default": [
        "AccountCircle",
        "Add",
        "Album",
        "BarChart",
        "Bedtime",
        "BrokenImage",
        "Check",
        "ChevronLeft",
        "ChevronRight",
        "Clear",
        "Close",
        "ContentCopy",
        "CropSquare",
        "Delete",
        "Download",
        "DragIndicator",
        "Edit",
        "Error",
        "Favorite",
        "FavoriteBorder",
        "Fullscreen",
        "FullscreenExit",
        "GridView",
        "Groups",
        "Headphones",
        "History",
        "Home",
        "HorizontalRule",
        "Info",
        "LibraryMusic",
        "Link",
        "Menu",
        "MoreHoriz",
        "MoreVert",
        "MusicNote",
        "Pause",
        "Person",
        "PersonAdd",
        "PlayArrow",
        "PushPin",
        "QuestionMark",
        "Radio",
        "Refresh",
        "Remove",
        "Repeat",
        "RepeatOne",
        "Search",
        "SearchOff",
        "Share",
        "Shuffle",
        "Speed",
        "Star",
        "Sync",
        "Warning",
    ],
}

AUTOMIRRORED = {
    "Filled": [
        "ArrowBack",
        "ArrowForward",
        "KeyboardArrowLeft",
        "KeyboardArrowRight",
        "List",
        "Login",
        "Logout",
        "MenuOpen",
        "OpenInNew",
        "PlaylistAdd",
        "QueueMusic",
        "VolumeDown",
        "VolumeMute",
        "VolumeOff",
        "VolumeUp",
    ],
    "Outlined": [
        "FormatListBulleted",
        "List",
        "Login",
        "Logout",
        "NavigateNext",
        "PlaylistAdd",
        "QueueMusic",
        "TrendingUp",
        "VolumeDown",
        "VolumeMute",
        "VolumeOff",
        "VolumeUp",
    ],
    "Rounded": [
        "QueueMusic",
    ],
}

STYLE_DIR_MAP = {
    "Filled": "materialicons",
    "Outlined": "materialiconsoutlined",
    "Rounded": "materialiconsround",
}


def fetch_icon_categories():
    cache_path = os.path.join(PROJECT_ROOT, "icon_categories.json")
    if os.path.exists(cache_path):
        with open(cache_path) as f:
            return json.load(f)

    url = "https://api.github.com/repos/google/material-design-icons/contents/"
    req = urllib.request.Request(
        url,
        headers={
            "User-Agent": "Metrolist/1.0",
            "Accept": "application/vnd.github.v3+json",
        },
    )
    data = json.loads(urllib.request.urlopen(req, timeout=15).read())
    src_sha = next((i["sha"] for i in data if i["name"] == "src"), None)
    if not src_sha:
        print("Could not find src/ directory SHA", file=sys.stderr)
        return {}

    req = urllib.request.Request(
        f"https://api.github.com/repos/google/material-design-icons/git/trees/{src_sha}?recursive=1",
        headers={
            "User-Agent": "Metrolist/1.0",
            "Accept": "application/vnd.github.v3+json",
        },
    )
    tree = json.loads(urllib.request.urlopen(req, timeout=120).read())

    result = {}
    for entry in tree["tree"]:
        parts = entry["path"].split("/")
        if len(parts) == 4 and parts[-1] == "24px.svg":
            cat, name_raw, style_dir = parts[0], parts[1], parts[2]
            key = name_raw.replace("_", "").replace("-", "")
            result.setdefault(key, {})[style_dir] = (cat, name_raw)

    with open(cache_path, "w") as f:
        json.dump(result, f, indent=2)
    print(f"Found {len(result)} unique icons", file=sys.stderr)
    return result


def to_key(name):
    return name.replace("_", "").replace("-", "").lower()


def fetch_svg_path(cat, name_raw, style_dir):
    url = f"https://raw.githubusercontent.com/google/material-design-icons/master/src/{cat}/{name_raw}/{style_dir}/24px.svg"
    try:
        req = urllib.request.Request(url, headers={"User-Agent": "Metrolist/1.0"})
        with urllib.request.urlopen(req, timeout=15) as resp:
            dom = minidom.parseString(resp.read())
            elements = []

            # Collect all non-fill="none" paths
            for p in dom.getElementsByTagName("path"):
                d = p.getAttribute("d")
                if d and d.strip() and p.getAttribute("fill") != "none":
                    elements.append(d.strip())

            # Collect rects (skip fill="none" clip rects)
            for r in dom.getElementsByTagName("rect"):
                if r.getAttribute("fill") == "none":
                    continue
                x = float(r.getAttribute("x") or "0")
                y = float(r.getAttribute("y") or "0")
                w = float(r.getAttribute("width") or "0")
                h = float(r.getAttribute("height") or "0")
                elements.append(f"M{x},{y}h{w}v{h}h-{w}Z")

            # Convert circles to path data
            for c in dom.getElementsByTagName("circle"):
                cx = float(c.getAttribute("cx") or "0")
                cy = float(c.getAttribute("cy") or "0")
                r = float(c.getAttribute("r") or "0")
                elements.append(
                    f"M{cx - r},{cy} A{r},{r} 0 1,0 {cx + r},{cy} A{r},{r} 0 1,0 {cx - r},{cy} Z"
                )

            dom.unlink()
            return " ".join(elements) if elements else None
    except Exception:
        return None


def gen_icon_block(icon_name, path_d, field_prefix, indent_level=1):
    """Generate Kotlin code for a single icon property."""
    i = "    " * indent_level
    prefix = f"{field_prefix}_{icon_name}"
    lines = [
        f"{i}val {icon_name}: ImageVector",
        f"{i}    get() = {prefix} ?: ImageVector.Builder(",
        f'{i}        name = "{icon_name}",',
        f"{i}        defaultWidth = 24.dp,",
        f"{i}        defaultHeight = 24.dp,",
        f"{i}        viewportWidth = 24f,",
        f"{i}        viewportHeight = 24f,",
        f"{i}    ).apply {{",
        f"{i}        addPath(",
        f'{i}            pathData = PathParser().parsePathString("{path_d}").toNodes(),',
        f"{i}            fill = SolidColor(Color.Black),",
        f"{i}        )",
        f"{i}    }}.build().also {{ {prefix} = it }}",
        f"{i}private var {prefix}: ImageVector? = null",
        "",
    ]
    return "\n".join(lines)


def generate_icons_file(categories):
    """Generate all icon files, one per style group."""
    os.makedirs(ICONS_DIR, exist_ok=True)
    failed = []
    fetched = 0
    files_written = []

    def icon_def(icon_name, style, style_dir, prefix):
        nonlocal fetched
        key = to_key(icon_name)
        variants = categories.get(key, {})
        info = variants.get(style_dir) or variants.get("materialicons")
        if info:
            cat, raw = info
            path_d = fetch_svg_path(cat, raw, style_dir)
            fetched += 1
            if path_d:
                return gen_icon_block(icon_name, path_d, prefix, indent_level=2)
        # fallback to filled
        if style_dir != "materialicons":
            info = variants.get("materialicons")
            if info:
                cat, raw = info
                path_d = fetch_svg_path(cat, raw, "materialicons")
                fetched += 1
                if path_d:
                    return gen_icon_block(icon_name, path_d, prefix, indent_level=2)
        failed.append(f"{style}.{icon_name}")
        return ""

    # --- MetrolistIconsFilled.kt (Filled + Default) ---
    all_filled = sorted(set(ICONS["Filled"] + ICONS["Default"]))
    if all_filled:
        lines = [
            "package com.metrolist.shared.ui.icons",
            "",
            "import androidx.compose.ui.graphics.Color",
            "import androidx.compose.ui.graphics.SolidColor",
            "import androidx.compose.ui.graphics.vector.ImageVector",
            "import androidx.compose.ui.graphics.vector.PathParser",
            "import androidx.compose.ui.unit.dp",
            "",
            "object MetrolistIconsFilled {",
        ]
        for icon_name in all_filled:
            block = icon_def(icon_name, "Filled", "materialicons", "_m_Filled")
            if block:
                lines.append(block)
        lines.append("}")
        path = os.path.join(ICONS_DIR, "MetrolistIconsFilled.kt")
        with open(path, "w") as f:
            f.write("\n".join(lines) + "\n")
        files_written.append(path)
        print(
            f"  Wrote filled icons ({len(all_filled)} icons): {path}", file=sys.stderr
        )

    # --- MetrolistIconsOutlined.kt ---
    outlined = ICONS["Outlined"]
    if outlined:
        lines = [
            "package com.metrolist.shared.ui.icons",
            "",
            "import androidx.compose.ui.graphics.Color",
            "import androidx.compose.ui.graphics.SolidColor",
            "import androidx.compose.ui.graphics.vector.ImageVector",
            "import androidx.compose.ui.graphics.vector.PathParser",
            "import androidx.compose.ui.unit.dp",
            "",
            "object MetrolistIconsOutlined {",
        ]
        for icon_name in sorted(outlined):
            block = icon_def(
                icon_name, "Outlined", "materialiconsoutlined", "_m_Outlined"
            )
            if block:
                lines.append(block)
        lines.append("}")
        path = os.path.join(ICONS_DIR, "MetrolistIconsOutlined.kt")
        with open(path, "w") as f:
            f.write("\n".join(lines) + "\n")
        files_written.append(path)
        print(
            f"  Wrote outlined icons ({len(outlined)} icons): {path}", file=sys.stderr
        )

    # --- MetrolistIconsRounded.kt ---
    rounded = ICONS["Rounded"]
    if rounded:
        lines = [
            "package com.metrolist.shared.ui.icons",
            "",
            "import androidx.compose.ui.graphics.Color",
            "import androidx.compose.ui.graphics.SolidColor",
            "import androidx.compose.ui.graphics.vector.ImageVector",
            "import androidx.compose.ui.graphics.vector.PathParser",
            "import androidx.compose.ui.unit.dp",
            "",
            "object MetrolistIconsRounded {",
        ]
        for icon_name in sorted(rounded):
            block = icon_def(icon_name, "Rounded", "materialiconsround", "_m_Rounded")
            if block:
                lines.append(block)
        lines.append("}")
        path = os.path.join(ICONS_DIR, "MetrolistIconsRounded.kt")
        with open(path, "w") as f:
            f.write("\n".join(lines) + "\n")
        files_written.append(path)
        print(f"  Wrote rounded icons ({len(rounded)} icons): {path}", file=sys.stderr)

    # --- MetrolistIconsAutoMirrored.kt ---
    am_styles = {}
    for style in ["Filled", "Outlined", "Rounded"]:
        icons = AUTOMIRRORED.get(style, [])
        if icons:
            am_styles[style] = sorted(icons)

    if am_styles:
        lines = [
            "package com.metrolist.shared.ui.icons",
            "",
            "import androidx.compose.ui.graphics.Color",
            "import androidx.compose.ui.graphics.SolidColor",
            "import androidx.compose.ui.graphics.vector.ImageVector",
            "import androidx.compose.ui.graphics.vector.PathParser",
            "import androidx.compose.ui.unit.dp",
            "",
            "object MetrolistIconsAutoMirrored {",
        ]
        for style in ["Filled", "Outlined", "Rounded"]:
            icons = am_styles.get(style, [])
            if not icons:
                continue
            style_dir = STYLE_DIR_MAP[style]
            lines.append(f"    object {style} {{")
            for icon_name in icons:
                key = to_key(icon_name)
                variants = categories.get(key, {})
                info = variants.get(style_dir) or variants.get("materialicons")
                path_d = None
                if info:
                    cat, raw = info
                    path_d = fetch_svg_path(cat, raw, style_dir)
                    fetched += 1
                if path_d:
                    prefix = f"_am_{style}_{icon_name}"
                    lines.append(f"        val {icon_name}: ImageVector")
                    lines.append(
                        f"            get() = {prefix} ?: ImageVector.Builder("
                    )
                    lines.append(
                        f'                name = "AutoMirrored.{style}.{icon_name}",'
                    )
                    lines.append(f"                defaultWidth = 24.dp,")
                    lines.append(f"                defaultHeight = 24.dp,")
                    lines.append(f"                viewportWidth = 24f,")
                    lines.append(f"                viewportHeight = 24f,")
                    lines.append(f"            ).apply {{")
                    lines.append(f"                addPath(")
                    lines.append(
                        f"                    pathData = PathParser().parsePathString("
                    )
                    lines.append(f'                        "{path_d}"')
                    lines.append(f"                    ).toNodes(),")
                    lines.append(f"                    fill = SolidColor(Color.Black),")
                    lines.append(f"                )")
                    lines.append(f"            }}.build().also {{ {prefix} = it }}")
                    lines.append(f"        private var {prefix}: ImageVector? = null")
                    lines.append("")
                    print(f"  ✓ AutoMirrored.{style}.{icon_name}", file=sys.stderr)
                else:
                    failed.append(f"AutoMirrored.{style}.{icon_name}")
                    print(f"  ✗ AutoMirrored.{style}.{icon_name}", file=sys.stderr)
            lines.append("    }")
        lines.append("}")
        path = os.path.join(ICONS_DIR, "MetrolistIconsAutoMirrored.kt")
        with open(path, "w") as f:
            f.write("\n".join(lines) + "\n")
        files_written.append(path)
        print(f"  Wrote auto-mirrored icons: {path}", file=sys.stderr)

    # --- MetrolistIcons.kt (thin facade) ---
    facade = [
        "package com.metrolist.shared.ui.icons",
        "",
        "/**",
        " * Custom Material Design icons for Metrolist.",
        " * Replaces the material-icons-extended dependency entirely.",
        " * Each icon style is defined in its own file (MetrolistIconsFilled.kt, etc.).",
        " */",
        "object MetrolistIcons {",
        "    val Filled get() = MetrolistIconsFilled",
        "    val Default get() = MetrolistIconsFilled",
        "    val Outlined get() = MetrolistIconsOutlined",
        "    val Rounded get() = MetrolistIconsRounded",
        "    val AutoMirrored get() = MetrolistIconsAutoMirrored",
        "}",
        "",
    ]
    path = os.path.join(ICONS_DIR, "MetrolistIcons.kt")
    with open(path, "w") as f:
        f.write("\n".join(facade))
    files_written.append(path)
    print(f"  Wrote facade: {path}", file=sys.stderr)

    return files_written, failed, fetched


if __name__ == "__main__":
    print("Loading icon categories...", file=sys.stderr)
    categories = fetch_icon_categories()
    print("Generating icon files...", file=sys.stderr)
    files, failed, fetched = generate_icons_file(categories)
    print(f"\nGenerated {len(files)} files, {fetched} icons fetched", file=sys.stderr)
    if failed:
        print(f"Failed: {len(failed)} icons", file=sys.stderr)
        for f in failed:
            print(f"  ✗ {f}", file=sys.stderr)
