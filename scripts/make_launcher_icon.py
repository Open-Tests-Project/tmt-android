#!/usr/bin/env python3
"""Make the app's launcher icon from the project's picture of it.

    python3 scripts/make_launcher_icon.py           writes the three drawables
    python3 scripts/make_launcher_icon.py --check   says whether they are up to date

The picture is design/icons/trail-making.svg, a shared file: a square of
1024, drawn in the shared repository from the colours of the tokens file.
Android cuts its own shape out of a square of 108 and may show only the
middle 72 of it, so the whole picture is laid on that middle: a place v of
the picture is at 18 + v * 72 / 1024. The band, the white line and the
field go on past the picture's edges, to the edges of the 108.

Three drawables come out, in app/src/main/res/drawable:
  ic_launcher_background.xml   the band, the white line and the field
  ic_launcher_foreground.xml   the trail and the three circles with their labels
  ic_launcher_monochrome.xml   the same in one colour, for a themed icon: the
                               circles as rings, the labels filled, the trail
                               between the rings
"""
import math
import re
import sys
import xml.etree.ElementTree as ET
from pathlib import Path

APP = Path(__file__).resolve().parent.parent
PICTURE = APP / "design" / "icons" / "trail-making.svg"
DRAWABLES = APP / "app" / "src" / "main" / "res" / "drawable"
SVG = "{http://www.w3.org/2000/svg}"
SCALE, EDGE = 72 / 1024, 18
# The ring of a circle in the one-colour picture, in units of the 1024 square.
RING = 24


def place(value):
    return EDGE + float(value) * SCALE


def number(value):
    return f"{value:.2f}".rstrip("0").rstrip(".")


def points(d):
    """The corners of a path written as M x y L x y ... with or without Z."""
    values = [float(v) for v in re.findall(r"-?\d+(?:\.\d+)?", d)]
    return list(zip(values[0::2], values[1::2]))


def polygon(corners, closed=True):
    return "M" + " L".join(f"{number(place(x))},{number(place(y))}" for x, y in corners) + ("Z" if closed else "")


def disc(x, y, r):
    cx, cy, radius = number(place(x) - r * SCALE), number(place(y)), number(r * SCALE)
    across = number(2 * r * SCALE)
    return f"M{cx},{cy}a{radius},{radius} 0 1,0 {across},0a{radius},{radius} 0 1,0 -{across},0Z"


def vector(rows, comment):
    lines = ['<?xml version="1.0" encoding="utf-8"?>', f"<!-- {comment}", "     Made by scripts/make_launcher_icon.py from design/icons/trail-making.svg: change it there. -->",
             '<vector xmlns:android="http://schemas.android.com/apk/res/android"',
             '    android:width="108dp" android:height="108dp" android:viewportWidth="108" android:viewportHeight="108">']
    for attributes in rows:
        lines.append("    <path " + " ".join(f'android:{name}="{value}"' for name, value in attributes.items()) + " />")
    lines.append("</vector>")
    return "\n".join(lines) + "\n"


def drawables():
    picture = ET.parse(PICTURE).getroot()
    rects = picture.findall(SVG + "rect")
    circles = picture.findall(SVG + "circle")
    paths = picture.findall(SVG + "path")
    field, band, line = rects
    trail = next(p for p in paths if p.get("stroke"))
    labels = [p for p in paths if not p.get("stroke")]

    # The background: the picture's three bands, each to the edges of the 108.
    band_bottom = place(band.get("height"))
    line_bottom = band_bottom + float(line.get("height")) * SCALE
    background = [
        {"fillColor": band.get("fill"), "pathData": f"M0,0h108v{number(band_bottom)}h-108z"},
        {"fillColor": line.get("fill"), "pathData": f"M0,{number(band_bottom)}h108v{number(line_bottom - band_bottom)}h-108z"},
        {"fillColor": field.get("fill"), "pathData": f"M0,{number(line_bottom)}h108v{number(108 - line_bottom)}h-108z"},
    ]

    # The foreground, back to front as the picture has it.
    foreground = [{
        "strokeColor": trail.get("stroke"), "strokeWidth": number(float(trail.get("stroke-width")) * SCALE),
        "strokeLineCap": "round", "strokeLineJoin": "round", "pathData": polygon(points(trail.get("d")), closed=False),
    }]
    for element in picture:
        if element.tag == SVG + "circle":
            foreground.append({"fillColor": element.get("fill"),
                               "pathData": disc(float(element.get("cx")), float(element.get("cy")), float(element.get("r")))})
        elif element in labels:
            foreground.append({"fillColor": element.get("fill"), "pathData": polygon(points(element.get("d")))})

    # One colour: Android takes only the shape and gives it the colour of the theme.
    ink = "#ffffff"
    centres = [(float(c.get("cx")), float(c.get("cy")), float(c.get("r"))) for c in circles]
    monochrome = []
    stops = points(trail.get("d"))
    for (x0, y0), (x1, y1) in zip(stops, stops[1:]):
        # The trail from the edge of one circle to the edge of the next.
        length = math.hypot(x1 - x0, y1 - y0)
        r0 = next(r for x, y, r in centres if (x, y) == (x0, y0))
        r1 = next(r for x, y, r in centres if (x, y) == (x1, y1))
        ux, uy = (x1 - x0) / length, (y1 - y0) / length
        monochrome.append({
            "strokeColor": ink, "strokeWidth": number(float(trail.get("stroke-width")) * SCALE),
            "pathData": polygon([(x0 + ux * r0, y0 + uy * r0), (x1 - ux * r1, y1 - uy * r1)], closed=False),
        })
    for x, y, r in centres:
        monochrome.append({"strokeColor": ink, "strokeWidth": number(RING * SCALE), "pathData": disc(x, y, r - RING / 2)})
    # A label is its filled shapes; a shape in the circle's own colour is a hole in the one before it.
    circle_fill = circles[0].get("fill")
    for element in labels:
        outline = polygon(points(element.get("d")))
        if element.get("fill") == circle_fill:
            monochrome[-1]["pathData"] += outline
            monochrome[-1]["fillType"] = "evenOdd"
        else:
            monochrome.append({"fillColor": ink, "pathData": outline})

    return {
        "ic_launcher_background.xml": vector(background, "The band, the white line and the field of the trail making icon: the colours of project.trail-making.icon in the tokens file."),
        "ic_launcher_foreground.xml": vector(foreground, "The trail and the circles 1, A, 2 of the trail making icon."),
        "ic_launcher_monochrome.xml": vector(monochrome, "The trail making icon in one colour, for a themed icon."),
    }


def main():
    check = "--check" in sys.argv[1:]
    stale = []
    for name, text in drawables().items():
        path = DRAWABLES / name
        if check:
            if not path.exists() or path.read_text() != text:
                stale.append(name)
        else:
            path.write_text(text)
            print("written ", path.relative_to(APP))
    if stale:
        print("not what the picture gives: " + ", ".join(stale) + ". Run scripts/make_launcher_icon.py.")
        return 1
    if check:
        print("The launcher icon is what design/icons/trail-making.svg gives.")
    return 0


if __name__ == "__main__":
    sys.exit(main())
