#!/usr/bin/env python3
"""Convert Phosphor fill SVGs to a Compose ImageVector source file.

Offline one-off generator (kept for reproducibility, like
generate_palette.py). Reads the MIT-licensed Phosphor core SVGs from
~/workspace/icon-sources/phosphor-src/core-main/assets/fill/ and
emits app/src/main/java/com/layzee/finance/ui/icons/PhosphorIcons.kt
with one ImageVector per entry in MAPPING (Material icon name ->
Phosphor file stem). Exits non-zero listing every missing SVG.
"""
import re
import sys
from pathlib import Path

FILL_DIR = Path.home() / "workspace/icon-sources/phosphor-src/core-main/assets/fill"
OUT = (
    Path.home()
    / "workspace/layzee-finance/app/src/main/java/com/layzee/finance/ui/icons/PhosphorIcons.kt"
)

# Material icon name -> Phosphor fill file stem (without -fill.svg).
MAPPING = {
    # Category set (CategoryIcons.kt keys / name fallbacks)
    "Restaurant": "fork-knife",
    "Fastfood": "hamburger",
    "LocalCafe": "coffee",
    "Cake": "cake",
    "DirectionsCar": "car",
    "DirectionsBus": "bus",
    "Train": "train",
    "Flight": "airplane",
    "LocalGasStation": "gas-pump",
    "TwoWheeler": "motorcycle",
    "ShoppingBag": "shopping-bag",
    "ShoppingCart": "shopping-cart",
    "Store": "storefront",
    "Receipt": "receipt",
    "ReceiptLong": "receipt",
    "Favorite": "heart",
    "MedicalServices": "first-aid-kit",
    "FitnessCenter": "barbell",
    "Spa": "flower-lotus",
    "SportsEsports": "game-controller",
    "SportsSoccer": "soccer-ball",
    "Movie": "film-slate",
    "MusicNote": "music-note",
    "Celebration": "confetti",
    "School": "graduation-cap",
    "MenuBook": "book-open",
    "Work": "briefcase",
    "Laptop": "laptop",
    "PhoneAndroid": "device-mobile",
    "Wifi": "wifi-high",
    "AttachMoney": "money",
    "Savings": "piggy-bank",
    "CreditCard": "credit-card",
    "AccountBalance": "bank",
    "Payments": "coins",
    "Wallet": "wallet",
    "AccountBalanceWallet": "wallet",
    "TrendingUp": "trend-up",
    "PieChart": "chart-pie",
    "Home": "house",
    "Apartment": "building-apartment",
    "Pets": "paw-print",
    "ChildCare": "baby",
    "Bolt": "lightning",
    "WaterDrop": "drop",
    "Lightbulb": "lightbulb",
    "VolunteerActivism": "hand-heart",
    "CardGiftcard": "gift",
    "BeachAccess": "umbrella",
    "Park": "tree",
    "Label": "tag",
    # Navigation
    "Settings": "gear",
    "SwapHoriz": "arrows-left-right",
    # Utility icons across screens/components
    "CalendarMonth": "calendar",
    "DateRange": "calendar",
    "Add": "plus",
    "Remove": "minus",
    "Delete": "trash",
    "DeleteOutline": "trash",
    "DeleteForever": "trash",
    "Edit": "pencil-simple",
    "Visibility": "eye",
    "VisibilityOff": "eye-slash",
    "Fingerprint": "fingerprint",
    "ExpandMore": "caret-down",
    "ExpandLess": "caret-up",
    "ChevronLeft": "caret-left",
    "ChevronRight": "caret-right",
    "KeyboardArrowLeft": "caret-left",
    "KeyboardArrowRight": "caret-right",
    "DragHandle": "dots-six-vertical",
    "Close": "x",
    "Clear": "x",
    "Check": "check",
    "Search": "magnifying-glass",
    "Restore": "arrow-counter-clockwise",
    "Lock": "lock",
    "List": "list",
    "Language": "translate",
    "FilterList": "funnel",
    "Description": "file-text",
    "DarkMode": "moon",
    "Notifications": "bell",
    "Calculate": "calculator",
    "Backup": "database",
    "Backspace": "backspace",
    "ArrowDownward": "arrow-down",
}

PATH_RE = re.compile(r'<path[^>]*\bd="([^"]+)"', re.S)
EVENODD_RE = re.compile(r'fill-rule="evenodd"|clip-rule="evenodd"')


def kotlin_string(s: str) -> str:
    return '"' + s.replace("\\", "\\\\").replace('"', '\\"') + '"'


def main() -> int:
    missing = []
    entries = []
    for material, stem in sorted(MAPPING.items()):
        svg_path = FILL_DIR / f"{stem}-fill.svg"
        if not svg_path.exists():
            missing.append(f"{material} -> {stem} ({svg_path.name} not found)")
            continue
        svg = svg_path.read_text()
        paths = PATH_RE.findall(svg)
        if not paths:
            missing.append(f"{material} -> {stem} (no <path d=...> in svg)")
            continue
        even_odd = bool(EVENODD_RE.search(svg))
        entries.append((material, stem, paths, even_odd))
    if missing:
        print("MISSING / UNPARSEABLE:")
        for m in missing:
            print(" -", m)
        return 1

    lines = []
    lines.append('@file:Suppress("MaxLineLength")')
    lines.append("")
    lines.append("package com.layzee.finance.ui.icons")
    lines.append("")
    lines.append("import androidx.compose.ui.graphics.Color")
    lines.append("import androidx.compose.ui.graphics.PathFillType")
    lines.append("import androidx.compose.ui.graphics.SolidColor")
    lines.append("import androidx.compose.ui.graphics.vector.ImageVector")
    lines.append("import androidx.compose.ui.graphics.vector.PathParser")
    lines.append("import androidx.compose.ui.unit.dp")
    lines.append("")
    lines.append("/**")
    lines.append(" * Phosphor icons (fill style), converted offline from the")
    lines.append(" * MIT-licensed Phosphor core SVG set by")
    lines.append(" * tools/convert_phosphor_icons.py. Viewport is Phosphor's")
    lines.append(" * native 256 grid; every glyph is a single-colour fill,")
    lines.append(" * tinted at the call site like Material icons before them.")
    lines.append(" * License: third_party/licenses/Phosphor-MIT.txt.")
    lines.append(" */")
    lines.append("object PhosphorIcons {")
    lines.append("    private fun icon(vararg paths: Pair<String, Boolean>): ImageVector {")
    lines.append("        val builder =")
    lines.append("            ImageVector.Builder(")
    lines.append('                name = "phosphor",')
    lines.append("                defaultWidth = 24.dp,")
    lines.append("                defaultHeight = 24.dp,")
    lines.append("                viewportWidth = 256f,")
    lines.append("                viewportHeight = 256f")
    lines.append("            )")
    lines.append("        for ((data, evenOdd) in paths) {")
    lines.append("            builder.addPath(")
    lines.append(
        "                pathData = PathParser().parsePathString(data).toNodes(),"
    )
    lines.append(
        "                pathFillType = if (evenOdd) PathFillType.EvenOdd else PathFillType.NonZero,"
    )
    lines.append("                fill = SolidColor(Color.Black)")
    lines.append("            )")
    lines.append("        }")
    lines.append("        return builder.build()")
    lines.append("    }")
    lines.append("")
    for material, stem, paths, even_odd in entries:
        pairs = ", ".join(
            f"{kotlin_string(p)} to {str(even_odd).lower()}" for p in paths
        )
        lines.append(f"    /** Phosphor `{stem}` (fill), replaces Material {material}. */")
        lines.append(f"    val {material}: ImageVector by lazy {{ icon({pairs}) }}")
        lines.append("")
    lines.append("}")
    OUT.parent.mkdir(parents=True, exist_ok=True)
    OUT.write_text("\n".join(lines))
    print(f"Wrote {OUT} with {len(entries)} icons.")
    return 0


if __name__ == "__main__":
    sys.exit(main())
