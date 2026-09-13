#!/usr/bin/env python3
"""
generate_material_symbols.py — fetch EXACT Material Symbols icons from Google Fonts
and emit Kotlin ImageVector definitions for Metrolist.

The icons on https://fonts.google.com/icons are Material Symbols, distributed as
variable fonts (960-unit design grid) in Google's material-design-icons repository.
This script downloads those fonts (cached in scripts/.fonts/), converts glyph
outlines into the same `materialSymbol(name, pathData)` format used by the generated
files in shared/.../ui/icons/, and can verify existing files against the font.

Usage
-----
Regenerate every icon in a generated file from the current fonts:

    python3 scripts/generate_material_symbols.py regen

Add one or more icons:

    python3 scripts/generate_material_symbols.py add LightMode DarkMode --style filled

Verify every icon in the generated files matches the font:

    python3 scripts/generate_material_symbols.py verify
"""

from __future__ import annotations

import argparse
import re
import sys
import urllib.parse
import urllib.request
from pathlib import Path

try:
    from fontTools.pens.basePen import BasePen
    from fontTools.ttLib import TTFont
except ImportError:  # pragma: no cover
    sys.exit("This script needs fonttools. Install it with: pip install fonttools")

ROOT = Path(__file__).resolve().parent.parent
ICON_DIR = ROOT / "shared/src/commonMain/kotlin/com/metrolist/shared/ui/icons"
FONT_DIR = Path(__file__).resolve().parent / ".fonts"

REPO = "https://github.com/google/material-design-icons/raw/master/variablefont"

STYLE_FONTS = {
    "filled": "MaterialSymbolsOutlined[FILL,GRAD,opsz,wght].ttf",
    "outlined": "MaterialSymbolsOutlined[FILL,GRAD,opsz,wght].ttf",
    "rounded": "MaterialSymbolsRounded[FILL,GRAD,opsz,wght].ttf",
    "sharp": "MaterialSymbolsSharp[FILL,GRAD,opsz,wght].ttf",
}

OUTPUT_FILES = {
    "filled": "MetrolistIconsFilled.kt",
    "outlined": "MetrolistIconsOutlined.kt",
    "rounded": "MetrolistIconsRounded.kt",
}

OBJECT_NAMES = {
    "filled": "MetrolistIconsFilled",
    "outlined": "MetrolistIconsOutlined",
    "rounded": "MetrolistIconsRounded",
}

DEFAULT_FILL = {
    "filled": 1.0,
}

LEGACY_GLYPHS = {
    "Clear": "close",
    "FavoriteBorder": "favorite",
    "NewReleases": "release_alert",
    "NotificationsNone": "notifications",
    "PeopleOutline": "group",
}

# Official SVGs checked into the generated file because the current variable font omits them.
STATIC_SVG_ICONS = {"DeviceUnknown", "PhoneAndroid", "PhoneIphone"}

AUTO_MIRRORED = {
    "arrow_back", "arrow_back_ios", "arrow_back_ios_new", "arrow_forward",
    "arrow_forward_ios", "arrow_left", "arrow_right", "arrow_right_alt",
    "arrow_upward", "arrow_downward", "backspace", "chevron_left", "chevron_right",
    "format_list_bulleted", "keyboard_arrow_left", "keyboard_arrow_right",
    "keyboard_backspace", "keyboard_return", "list", "login", "logout", "menu_open",
    "navigate_before", "navigate_next", "open_in_new", "playlist_add",
    "playlist_add_check", "queue_music", "reply", "send", "start", "trending_up",
    "undo", "volume_down", "volume_mute", "volume_off", "volume_up",
}


def icon_to_glyph(name: str) -> str:
    s = re.sub(r"(?<=[a-z0-9])(?=[A-Z])", "_", name)
    s = re.sub(r"(?<=[A-Z])(?=[A-Z][a-z])", "_", s)
    s = re.sub(r"(?<=[a-z])(?=[0-9])", "_", s)
    return s.lower()


def glyph_for(name: str) -> str:
    return LEGACY_GLYPHS.get(name, icon_to_glyph(name))


class CompactPen(BasePen):
    def __init__(self, glyphSet):
        super().__init__(glyphSet)
        self.commands: list[str] = []
        self._pos = (0.0, 0.0)

    @staticmethod
    def _num(value: float) -> str:
        text = f"{value:.3f}".rstrip("0").rstrip(".")
        return text if text not in ("", "-0") else "0"

    def _moveTo(self, pt):
        self.commands.append(f"M{self._num(pt[0])}{self._num(-pt[1])}")
        self._pos = pt

    def _lineTo(self, pt):
        x, y = pt
        px, py = self._pos
        if x == px:
            self.commands.append(f"V{self._num(-y)}")
        elif y == py:
            self.commands.append(f"H{self._num(x)}")
        else:
            self.commands.append(f"L{self._num(x)}{self._num(-y)}")
        self._pos = pt

    def _curveToOne(self, p1, p2, p3):
        self.commands.append(
            f"C{self._num(p1[0])}{self._num(-p1[1])} {self._num(p2[0])}{self._num(-p2[1])} "
            f"{self._num(p3[0])}{self._num(-p3[1])}"
        )
        self._pos = p3

    def _qCurveToOne(self, p1, p2):
        self.commands.append(
            f"Q{self._num(p1[0])}{self._num(-p1[1])} {self._num(p2[0])}{self._num(-p2[1])}"
        )
        self._pos = p2

    def _closePath(self):
        self.commands.append("Z")

    def path(self) -> str:
        return "".join(self.commands)


_font_cache: dict[tuple[str, float | None], TTFont] = {}


def get_font(style: str, fill: float | None, glyphs: set[str] | None = None) -> TTFont:
    key = (style, fill)
    if key in _font_cache:
        return _font_cache[key]
    FONT_DIR.mkdir(parents=True, exist_ok=True)
    filename = STYLE_FONTS[style]
    path = FONT_DIR / filename
    if not path.exists():
        url = f"{REPO}/{urllib.parse.quote(filename)}"
        print(f"[*] Downloading {filename} ...")
        request = urllib.request.Request(url, headers={"User-Agent": "metrolist-icon-generator"})
        with urllib.request.urlopen(request, timeout=180) as response, open(path, "wb") as out:
            out.write(response.read())
    font = TTFont(path)
    if fill:
        from fontTools.subset import Options, Subsetter
        from fontTools.varLib.instancer import instantiateVariableFont
        if glyphs:
            available = set(font.getGlyphOrder())
            wanted = sorted(glyphs & available)
            if wanted:
                opt = Options()
                opt.notdef_outline = True
                opt.recalc_bounds = True
                subsetter = Subsetter(options=opt)
                subsetter.populate(glyphs=wanted)
                subsetter.subset(font)
        font = instantiateVariableFont(font, {"FILL": float(fill)}, inplace=True)
    _font_cache[key] = font
    return font


def extract_glyph(font: TTFont, glyph: str) -> str:
    pen = CompactPen(font.getGlyphSet())
    font.getGlyphSet()[glyph].draw(pen)
    return pen.path()


_ENTRY_RE = re.compile(
    r"val (\w+): ImageVector by lazy \{\s+materialSymbol\(\s+name = \"[^\"]+\",\s+pathData = \"([^\"]+)\",\s+\)\s+\}",
    re.MULTILINE
)


def parse_existing(path: Path) -> dict[str, str]:
    if not path.exists():
        return {}
    text = path.read_text()
    return dict(_ENTRY_RE.findall(text))


def write_file(style: str, entries: dict[str, str]) -> None:
    out_path = ICON_DIR / OUTPUT_FILES[style]
    obj = OBJECT_NAMES[style]
    lines = [
        '@file:Suppress("ktlint:standard:max-line-length")',
        "",
        "package com.metrolist.shared.ui.icons",
        "",
        "import androidx.compose.ui.graphics.vector.ImageVector",
        "",
        "// Generated by scripts/generate_material_symbols.py from Google Material Symbols.",
        f"object {obj} {{",
    ]
    for name, path_data in entries.items():
        lines.append(f"    val {name}: ImageVector by lazy {{")
        lines.append("        materialSymbol(")
        lines.append(f'            name = "{style.capitalize()}.{name}",')
        lines.append(f'            pathData = "{path_data}",')
        lines.append("        )")
        lines.append("    }")
        lines.append("")
    lines.append("}")
    out_path.write_text("\n".join(lines) + "\n")
    print(f"[*] Wrote {out_path.relative_to(ROOT)} ({len(entries)} icons)")


def verify(styles: list[str], fill: float | None) -> int:
    mismatches = missing = 0
    for style in styles:
        if style not in OUTPUT_FILES: continue
        path = ICON_DIR / OUTPUT_FILES[style]
        entries = parse_existing(path)
        if not entries: continue
        resolved = _resolve_fill(style, fill)
        glyphs = {glyph_for(name) for name in entries}
        font = get_font(style, resolved, glyphs)
        for name, existing in entries.items():
            glyph = glyph_for(name)
            try:
                generated = extract_glyph(font, glyph)
            except KeyError:
                if name not in LEGACY_GLYPHS and name not in STATIC_SVG_ICONS:
                    missing += 1
                continue
            if existing != generated:
                mismatches += 1
        print(f"[*] {style}: {len(entries) - mismatches - missing}/{len(entries)} icons matched")
    return mismatches + missing


def regen(styles: list[str], fill: float | None) -> int:
    for style in styles:
        if style not in OUTPUT_FILES: continue
        out_path = ICON_DIR / OUTPUT_FILES[style]
        entries = parse_existing(out_path)
        if not entries: continue
        resolved = _resolve_fill(style, fill)
        glyphs = {glyph_for(name) for name in entries}
        font = get_font(style, resolved, glyphs)
        new_entries = {name: extract_glyph(font, glyph_for(name)) for name in entries if glyph_for(name) in font.getGlyphOrder()}
        # Merge missing
        for name in entries:
            if name not in new_entries: new_entries[name] = entries[name]
        write_file(style, dict(sorted(new_entries.items())))
    return 0


def add_icons(style: str, names: list[str], fill: float | None) -> int:
    out_path = ICON_DIR / OUTPUT_FILES[style]
    entries = parse_existing(out_path)
    resolved = _resolve_fill(style, fill)
    glyphs = {glyph_for(n) for n in names}
    font = get_font(style, resolved, glyphs)
    for name in names:
        glyph = glyph_for(name)
        if glyph in font.getGlyphOrder():
            entries[name] = extract_glyph(font, glyph)
            print(f"[+] Added {style}.{name}")
    write_file(style, dict(sorted(entries.items())))
    return len(names)


def _resolve_fill(style: str, fill: float | None) -> float | None:
    return fill if fill is not None else DEFAULT_FILL.get(style)


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    sub = parser.add_subparsers(dest="command", required=True)
    add = sub.add_parser("add")
    add.add_argument("names", nargs="+")
    add.add_argument("--style", choices=STYLE_FONTS, default="filled")
    add.add_argument("--fill", type=float, default=None)
    ver = sub.add_parser("verify")
    ver.add_argument("--style", choices=STYLE_FONTS, nargs="+", default=["filled", "outlined", "rounded"])
    ver.add_argument("--fill", type=float, default=None)
    re = sub.add_parser("regen")
    re.add_argument("--style", choices=STYLE_FONTS, nargs="+", default=["filled", "outlined", "rounded"])
    re.add_argument("--fill", type=float, default=None)
    args = parser.parse_args()
    if args.command == "add": add_icons(args.style, args.names, args.fill)
    elif args.command == "regen": regen(args.style, args.fill)
    else: verify(args.style, args.fill)


if __name__ == "__main__":
    main()
