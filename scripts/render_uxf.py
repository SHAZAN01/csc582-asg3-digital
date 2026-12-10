#!/usr/bin/env python3
"""Renders UMLet .uxf files to PNG.

python3 scripts/render_uxf.py diagrams/*.uxf

Only handles the parts of UMLet I use here (classes, objects, notes, relations
with the usual arrow types). The .uxf is the source; it also opens in UMLetino.
Needs: pip install cairocffi
"""
import math
import pathlib
import sys
import xml.etree.ElementTree as ET

import cairocffi as cairo

FONT = 14.0
LINE = 17.0
MARGIN = 20
COLORS = {"white": (1, 1, 1), "yellow": (1, 1, 0.8), "orange": (1, 0.85, 0.6),
          "green": (0.85, 1, 0.85), "blue": (0.85, 0.92, 1), "gray": (0.92, 0.92, 0.92),
          "red": (1, 0.85, 0.85), "pink": (1, 0.9, 0.95)}


def parse_markup(text):
    style = {"bold": False, "italic": False, "underline": False}
    while len(text) >= 2:
        if text[0] == "*" and text[-1] == "*":
            style["bold"] = True
        elif text[0] == "/" and text[-1] == "/" and not text.startswith("//"):
            style["italic"] = True
        elif text[0] == "_" and text[-1] == "_":
            style["underline"] = True
        else:
            break
        text = text[1:-1]
    return text, style


def set_font(ctx, style):
    ctx.select_font_face("DejaVu Sans",
                         cairo.FONT_SLANT_ITALIC if style["italic"] else cairo.FONT_SLANT_NORMAL,
                         cairo.FONT_WEIGHT_BOLD if style["bold"] else cairo.FONT_WEIGHT_NORMAL)
    ctx.set_font_size(FONT)


def draw_text(ctx, text, x, y, align, width):
    text, style = parse_markup(text)
    set_font(ctx, style)
    adv = ctx.text_extents(text)[4]
    if align == "center":
        tx = x + (width - adv) / 2
    elif align == "right":
        tx = x + width - adv - 6
    else:
        tx = x + 6
    ctx.move_to(tx, y)
    ctx.show_text(text)
    if style["underline"]:
        ctx.set_line_width(1)
        ctx.move_to(tx, y + 2)
        ctx.line_to(tx + adv, y + 2)
        ctx.stroke()


def box(ctx, el, kind):
    x, y, w, h = el["x"], el["y"], el["w"], el["h"]
    lines = el["text"].split("\n")
    bg = (1, 1, 1)
    halign = None
    content = []
    for ln in lines:
        s = ln.strip()
        if s.startswith("bg="):
            bg = COLORS.get(s[3:], bg)
        elif s.startswith("halign="):
            halign = s[7:]
        elif s.startswith(("fg=", "valign=", "fontsize=", "layer=", "group=")):
            continue
        else:
            content.append(ln.rstrip())
    if kind == "Text":
        yy = y + LINE
        ctx.set_source_rgb(0, 0, 0)
        for ln in content:
            draw_text(ctx, ln, x, yy, halign or "left", w)
            yy += LINE
        return
    ctx.set_source_rgb(*bg)
    if kind == "UMLNote":
        f = 12
        ctx.move_to(x, y)
        ctx.line_to(x + w - f, y)
        ctx.line_to(x + w, y + f)
        ctx.line_to(x + w, y + h)
        ctx.line_to(x, y + h)
        ctx.close_path()
        ctx.fill_preserve()
        ctx.set_source_rgb(0, 0, 0)
        ctx.set_line_width(1)
        ctx.stroke()
        ctx.move_to(x + w - f, y)
        ctx.line_to(x + w - f, y + f)
        ctx.line_to(x + w, y + f)
        ctx.stroke()
    else:
        ctx.rectangle(x, y, w, h)
        ctx.fill_preserve()
        ctx.set_source_rgb(0, 0, 0)
        ctx.set_line_width(1)
        ctx.stroke()
    ctx.set_source_rgb(0, 0, 0)
    yy = y + LINE
    section = 0
    for ln in content:
        if ln.strip() == "--":
            ctx.set_line_width(1)
            ctx.move_to(x, yy - LINE + 6)
            ctx.line_to(x + w, yy - LINE + 6)
            ctx.stroke()
            yy += 5
            section += 1
            continue
        align = halign or ("center" if (section == 0 and kind in ("UMLClass", "UMLObject")) else "left")
        draw_text(ctx, ln, x, yy, align, w)
        yy += LINE


def arrowhead(ctx, tip, prev, kind, dashed):
    ang = math.atan2(tip[1] - prev[1], tip[0] - prev[0])
    size = 14
    p1 = (tip[0] - size * math.cos(ang - 0.45), tip[1] - size * math.sin(ang - 0.45))
    p2 = (tip[0] - size * math.cos(ang + 0.45), tip[1] - size * math.sin(ang + 0.45))
    ctx.set_dash([])
    if kind == "triangle":
        ctx.move_to(*tip)
        ctx.line_to(*p1)
        ctx.line_to(*p2)
        ctx.close_path()
        ctx.set_source_rgb(1, 1, 1)
        ctx.fill_preserve()
        ctx.set_source_rgb(0, 0, 0)
        ctx.stroke()
    elif kind == "open":
        ctx.move_to(*p1)
        ctx.line_to(*tip)
        ctx.line_to(*p2)
        ctx.stroke()
    elif kind in ("diamond", "fdiamond"):
        d = 10
        back = (tip[0] - 2 * d * math.cos(ang), tip[1] - 2 * d * math.sin(ang))
        side1 = (tip[0] - d * math.cos(ang) + 6 * math.sin(ang), tip[1] - d * math.sin(ang) - 6 * math.cos(ang))
        side2 = (tip[0] - d * math.cos(ang) - 6 * math.sin(ang), tip[1] - d * math.sin(ang) + 6 * math.cos(ang))
        ctx.move_to(*tip)
        ctx.line_to(*side1)
        ctx.line_to(*back)
        ctx.line_to(*side2)
        ctx.close_path()
        ctx.set_source_rgb(*((0, 0, 0) if kind == "fdiamond" else (1, 1, 1)))
        ctx.fill_preserve()
        ctx.set_source_rgb(0, 0, 0)
        ctx.stroke()


def marker(spec):
    if spec.startswith("<<<<<") or spec.endswith(">>>>>"):
        return "fdiamond"
    if spec.startswith("<<<<") or spec.endswith(">>>>"):
        return "diamond"
    if spec in ("<<", ">>"):
        return "triangle"
    if spec in ("<", ">"):
        return "open"
    return None


def relation(ctx, el):
    lt = "-"
    m1 = m2 = None
    label = []
    for ln in el["text"].split("\n"):
        s = ln.strip()
        if s.startswith("lt="):
            lt = s[3:]
        elif s.startswith("m1="):
            m1 = s[3:]
        elif s.startswith("m2="):
            m2 = s[3:]
        elif s and not s.startswith(("fg=", "bg=", "layer=")):
            label.append(s)
    nums = [float(v) for v in el["add"].split(";") if v.strip()]
    pts = [(el["x"] + nums[i], el["y"] + nums[i + 1]) for i in range(0, len(nums) - 1, 2)]
    dashed = "." in lt
    core = lt.replace(".", "-")
    i = core.find("-")
    j = core.rfind("-")
    start, end = core[:i], core[j + 1:]
    ctx.set_source_rgb(0, 0, 0)
    ctx.set_line_width(1)
    ctx.set_dash([6, 4] if dashed else [])
    ctx.move_to(*pts[0])
    for p in pts[1:]:
        ctx.line_to(*p)
    ctx.stroke()
    ms, me = marker(start), marker(end)
    if ms:
        arrowhead(ctx, pts[0], pts[1], ms, dashed)
    if me:
        arrowhead(ctx, pts[-1], pts[-2], me, dashed)
    ctx.set_dash([])
    set_font(ctx, {"bold": False, "italic": False, "underline": False})
    ctx.set_font_size(12)
    for text, end, prev in ((m1, pts[0], pts[1]), (m2, pts[-1], pts[-2])):
        if not text:
            continue
        adv = ctx.text_extents(text)[4]
        dx, dy = prev[0] - end[0], prev[1] - end[1]
        if abs(dx) >= abs(dy):          # horizontal segment: sit above the line, outside the box
            tx = end[0] + 8 if dx > 0 else end[0] - adv - 8
            ty = end[1] - 5
        else:                           # vertical segment: sit beside the line, outside the box
            tx = end[0] + 6
            ty = end[1] + 18 if dy > 0 else end[1] - 8
        ctx.move_to(tx, ty)
        ctx.show_text(text)
    if label:
        mid = len(pts) // 2
        a, b = pts[mid - 1], pts[mid]
        mx, my = (a[0] + b[0]) / 2 + 6, (a[1] + b[1]) / 2 - 4
        for k, t in enumerate(label):
            ctx.move_to(mx, my + k * 14)
            ctx.show_text(t)


def render(path):
    root = ET.parse(path).getroot()
    els = []
    for e in root.findall("element"):
        c = e.find("coordinates")
        els.append({"id": e.findtext("id"), "x": int(c.findtext("x")), "y": int(c.findtext("y")),
                    "w": int(c.findtext("w")), "h": int(c.findtext("h")),
                    "text": e.findtext("panel_attributes") or "",
                    "add": e.findtext("additional_attributes") or ""})
    minx = min(e["x"] for e in els) - MARGIN
    miny = min(e["y"] for e in els) - MARGIN
    maxx = max(e["x"] + e["w"] + (160 if e["id"] == "Relation" else 0) for e in els) + MARGIN
    maxy = max(e["y"] + e["h"] for e in els) + MARGIN
    surf = cairo.ImageSurface(cairo.FORMAT_RGB24, maxx - minx, maxy - miny)
    ctx = cairo.Context(surf)
    ctx.set_source_rgb(1, 1, 1)
    ctx.paint()
    ctx.translate(-minx, -miny)
    for e in els:
        if e["id"] != "Relation":
            box(ctx, e, e["id"])
    for e in els:
        if e["id"] == "Relation":
            relation(ctx, e)
    out = pathlib.Path(path).with_suffix(".png")
    surf.write_to_png(str(out))
    print("wrote", out)


if __name__ == "__main__":
    for p in sys.argv[1:]:
        render(p)
