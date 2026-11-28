#!/usr/bin/env python3
"""Generate the Layzee Finance Daak-clean palette with Material Color Utilities.

Offline, build-time only: the app ships the committed hex values in
ui/theme/Tokens.kt and has NO runtime color dependency.

Run:  ~/workspace/tools/palette-venv/bin/python tools/generate_palette.py
Lib:  pip install material-color-utilities (port: materialyoucolor)

Anchors: Daak-clean layout with the Money Manager palette (owner
direction 2026-11-25, sampled from that app's own store screenshots):
background #F7F8FA, ink #26282D, secondary #8A919C, expense #F23B2B,
brand/income blue #1899FC, FAB coral #FD6153. Everything else is a
tone of one of the seed families.
"""

from material_color_utilities import Hct, TonalPalette


def argb(hex_str: str) -> int:
    return int("FF" + hex_str.lstrip("#"), 16)


def hex_of(value: int) -> str:
    return "#%06X" % (value & 0xFFFFFF)


def palette_of(seed: str, chroma_scale: float = 1.0) -> TonalPalette:
    hct = Hct(argb(seed))
    return TonalPalette(hct.hue, hct.chroma * chroma_scale)


def scale(name: str, seed: str, tones: list[int]) -> list[str]:
    palette = palette_of(seed)
    return [f"val {name}{t} = Color(0x{hex_of(palette.get_argb(t))[1:]})" for t in tones]


def main() -> None:
    lines: list[str] = []
    lines += scale("Neutral", "#26282D", [0, 4, 6, 10, 12, 17, 22, 24, 30, 40, 50, 60, 70, 80, 90, 92, 95, 98, 99, 100])
    lines += scale("ExpenseTone", "#F23B2B", [30, 40, 50, 80, 90, 95])
    lines += scale("IncomeTone", "#1899FC", [30, 40, 50, 80, 90, 95])

    # Category hue families: pastel badge tint (tone 90) + strong tone (tone 45),
    # and a pie-slice tone (55) per family.
    families = {
        "Red": "#F23B2B",
        "Orange": "#E07B39",
        "Amber": "#D9A441",
        "Green": "#3F9E4D",
        "Teal": "#2E8C83",
        "Blue": "#1899FC",
        "Indigo": "#5B5BD6",
        "Violet": "#8A5FBF",
        "Pink": "#D1608A",
        "Brown": "#8C5E3C",
    }
    for name, seed in families.items():
        # Badges are muted pastels (Daak-clean): chroma capped to 35%.
        # Pie slices keep more presence: chroma capped to 75%.
        badge = palette_of(seed, chroma_scale=0.35)
        pie = palette_of(seed, chroma_scale=0.75)
        lines.append(f"val Badge{name}Bg = Color(0x{hex_of(badge.get_argb(90))[1:]})")
        lines.append(f"val Badge{name}Fg = Color(0x{hex_of(badge.get_argb(35))[1:]})")
        lines.append(f"val Pie{name} = Color(0x{hex_of(pie.get_argb(55))[1:]})")

    print("\n".join(lines))


if __name__ == "__main__":
    main()
