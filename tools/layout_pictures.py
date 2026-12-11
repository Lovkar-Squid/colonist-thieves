"""Draws the Hideout windows' layouts the way BlockUI would, from the .xml, with the game's font and textures.

Not a game capture: positions, sizes, text scales and wrap come from the layout files, the sentences from
en_us.json, glyph shapes and advances from the vanilla font in the client jars, the paper and button
textures from MineColonies' jar (drawn stretched to the pane's size). Rows are sample data; the Fit rules
of client/Fit.java (shrink, then cut with dots; wrap in two lines) are repeated here.

Needs PIL and THIEVES_LIBS (the client jars, as check-all.sh sets it).
Run:  python tools/layout_pictures.py      writes docs/screenshots/2026-12-10-*-layout.png
Fails (exit 1) if a pane reaches past the paper or the list it sits in, if any pane (or its ink) starts under the
tab strip, or two text lines in a row touch.

The tab strip: in the game the window's tabs hang over the left of the paper. Measured on in-game shots of the
Hideout's windows (1920x1080, GUI scale 4, the window's x 0 at pixel 580): the strip's last light edge is at pixel
628, which is x 12 of the 190-wide layout. The paper itself is painted from x 10, so the free paper is 12 to 180;
TABS_RIGHT keeps half a pixel of margin on that measurement, and the windows start their content at x 14.
"""
import glob, io, json, math, os, pathlib, sys, xml.etree.ElementTree as ET, zipfile
from PIL import Image

ROOT = pathlib.Path(__file__).resolve().parent.parent
GUI = ROOT / "resources/assets/colonist_thieves/gui"
LANG = json.loads((ROOT / "resources/assets/colonist_thieves/lang/en_us.json").read_text(encoding="utf-8"))
LIBS = os.environ.get("THIEVES_LIBS", os.environ.get("WAR_LIBS", "D:/Claude/addon-rig-caw040/warlibs"))
OUT = ROOT / "docs/screenshots"
ZOOM = 4
TABS_RIGHT = 12.5      # window x up to which the tab strip covers the paper in game (see the docstring)
COL = {"black": (0, 0, 0), "dark_gray": (85, 85, 85), "dark_red": (170, 0, 0), "dark_aqua": (0, 170, 170),
       "dark_green": (0, 170, 0), "gold": (255, 170, 0)}
JARS = [zipfile.ZipFile(j) for j in sorted(glob.glob(os.path.join(LIBS, "*.jar")))]


def asset(path):
    for z in JARS:
        if path in z.namelist():
            return z.read(path)
    raise FileNotFoundError(path)


def texture(res):
    ns, path = res.split(":")
    return Image.open(io.BytesIO(asset(f"assets/{ns}/{path}"))).convert("RGBA")


def load_font():
    out = {}
    adv = dict(json.loads(asset("assets/minecraft/font/include/space.json"))["providers"][0]["advances"])
    for p in json.loads(asset("assets/minecraft/font/include/default.json"))["providers"]:
        if p["type"] != "bitmap":
            continue
        ns, path = p["file"].split(":")
        img = Image.open(io.BytesIO(asset(f"assets/{ns}/textures/{path}"))).convert("RGBA")
        rows = p["chars"]
        cw, ch = img.width // len(rows[0]), img.height // len(rows)
        scale = p.get("height", 8) / ch
        px = img.load()
        for r, row in enumerate(rows):
            for c, cp in enumerate(row):
                if cp == "\u0000" or cp in out:
                    continue
                w = next((x + 1 for x in range(cw - 1, -1, -1) if any(px[c * cw + x, r * ch + y][3] for y in range(ch))), 0)
                out[cp] = (img.crop((c * cw, r * ch, (c + 1) * cw, (r + 1) * ch)), w, scale)
                adv.setdefault(cp, int(0.5 + w * scale) + 1)
    return out, adv


GLYPHS, ADV = load_font()


def width(t):
    return sum(ADV.get(c, 6) for c in t)


def split(text, limit):
    out, cur = [], ""
    for word in text.split(" "):
        j = word if not cur else cur + " " + word
        if not cur or width(j) <= limit:
            cur = j
        else:
            out.append(cur)
            cur = word
    out.append(cur)
    return out


def fit_line(text, w, base, least):
    """Fit.line: (text, scale)."""
    wide = max(1, width(text))
    scale, shown = base, text
    if wide * base > w:
        scale = max(least, w / wide)
        if wide * scale > w:
            room = int(w / scale) - width("...")
            cut = ""
            for ch in text:
                if width(cut + ch) > room:
                    break
                cut += ch
            shown = cut + "..."
    return shown, scale


def fit_wrapped(text, w, lines, base, least):
    """Fit.wrapped: (text, scale)."""
    scale = base
    while scale > least + 1e-9 and len(split(text, int(w / scale))) > lines:
        scale = max(least, scale - 0.05)
    shown = text
    if len(split(text, int(w / scale))) > lines:
        keep = len(text)
        while keep > 0 and len(split(text[:keep] + "...", int(w / scale))) > lines:
            keep -= 1
        shown = text[:keep] + "..."
    return shown, scale


def lang(label):
    if label and label.startswith("$(") and label.endswith(")"):
        return LANG[label[2:-1]]
    return label or ""


def tr(key, *args):
    t = LANG["com.colonist_thieves." + key]
    for i, a in enumerate(args, 1):
        t = t.replace(f"%{i}$s", str(a))
    for a in args:
        t = t.replace("%s", str(a), 1)
    return t.replace("%%", "%")


class Canvas:
    def __init__(self, w, h):
        self.img = Image.new("RGBA", (w * ZOOM, h * ZOOM), (0, 0, 0, 0))
        self.boxes = []      # (kind, x0, y0, x1, y1, owner) in window pixels, for the overlap checks

    def text(self, x, y, text, scale, colour):
        cx = x
        for ch in text:
            g = GLYPHS.get(ch)
            if g:
                cell, w, gs = g
                if w:
                    piece = cell.crop((0, 0, w, cell.height))
                    size = (max(1, round(piece.width * gs * scale * ZOOM)), max(1, round(piece.height * gs * scale * ZOOM)))
                    piece = piece.resize(size, Image.NEAREST)
                    tint = Image.new("RGBA", piece.size, COL[colour] + (255,))
                    tint.putalpha(piece.getchannel("A"))
                    self.img.alpha_composite(tint, (round(cx * ZOOM), round(y * ZOOM)))
            cx += ADV.get(ch, 6) * scale
        return cx

    def pane_text(self, x, y, w, h, scale, text, colour, wrap, owner, align="TOP_LEFT"):
        """Draws what BlockUI would and records the ink's box (glyph rows are 7 high of the 8).

        A text pane's own default is MIDDLE_LEFT: the lines are centred in the pane's height, so a one-line
        text in a taller pane sits in its middle, not at its top. Only a TOP_* align hangs them from the top.
        """
        lines = split(text, int(w / scale))
        room = (int(h / scale) + 1) // 9 if wrap else 1
        lines = lines[:room]
        if not align.startswith("TOP"):
            y += (h - len(lines) * 9 * scale) / 2
        for i, l in enumerate(lines):
            self.text(x, y + i * 9 * scale, l, scale, colour)
            self.boxes.append(("ink", x, y + i * 9 * scale, x + width(l) * scale, y + i * 9 * scale + 8 * scale, owner))
        return len(split(text, int(w / scale))) > room

    def image(self, x, y, w, h, src):
        self.img.alpha_composite(texture(src).resize((w * ZOOM, h * ZOOM), Image.NEAREST), (x * ZOOM, y * ZOOM))

    def button(self, x, y, w, h, src, label, owner):
        self.image(x, y, w, h, src)
        lw = width(label)
        self.text(x + (w - lw) / 2, y + (h - 8) / 2, label, 1.0, "black")
        self.boxes.append(("button", x, y, x + w, y + h, owner))

    def outline(self, x, y, w, h):
        px = self.img.load()
        for i in range(w * ZOOM):
            for yy in (y * ZOOM, (y + h) * ZOOM - 1):
                if 0 <= yy < self.img.height:
                    px[x * ZOOM + i, yy] = (120, 90, 50, 255)
        for j in range(h * ZOOM):
            for xx in (x * ZOOM, (x + w) * ZOOM - 1):
                if 0 <= j + y * ZOOM < self.img.height and xx < self.img.width:
                    px[xx, y * ZOOM + j] = (120, 90, 50, 255)


def paper_limits():
    """First and last window pixel row and column the paper painted (opaque, less the dark edge line)."""
    t = texture("minecolonies:textures/gui/builderhut/builder_paper.png")
    W, H = t.size
    px = t.load()
    xs = [x for x in range(W) if px[x, H // 2][3] > 200]
    ys = [y for y in range(H) if px[W // 2, y][3] > 200]
    sx, sy = 190 / W, 244 / H
    return (xs[0] + 1) * sx, (xs[-1]) * sx, (ys[0] + 1) * sy, (ys[-1]) * sy


PAPER = paper_limits()
problems = []


def verify(name, c, lists):
    x0, x1, y0, y1 = PAPER
    for kind, ax, ay, bx, by, owner in c.boxes:
        if kind in ("pane", "ink", "button", "list") and ax < TABS_RIGHT:
            problems.append(f"{name}: {owner} starts at x {ax:.1f}, under the tab strip (free paper starts at x {TABS_RIGHT})")
    for kind, ax, ay, bx, by, owner in c.boxes:
        if kind in ("ink", "button") and (ax < x0 - 0.5 or bx > x1 + 0.5 or by > y1 + 0.5):
            problems.append(f"{name}: {owner} reaches past the paper ({ax:.0f},{ay:.0f},{bx:.0f},{by:.0f}; paper x {x0:.0f}-{x1:.0f}, bottom {y1:.0f})")
    for owner, lx0, ly0, lx1, ly1 in lists:
        if ly1 > y1 + 0.5:
            problems.append(f"{name}: list {owner} ends at {ly1} but the paper ends at {y1:.0f}")
    # a list's rows: ink must stay inside the list's box, and two ink lines of different panes may not touch
    inks = [b for b in c.boxes if b[0] == "ink"]
    for owner, lx0, ly0, lx1, ly1 in lists:
        for _, ax, ay, bx, by, o in inks:
            if o.startswith(owner + ":") and (bx > lx1 - 8 + 0.5 or by > ly1 + 0.5):
                problems.append(f"{name}: {o} spills out of list {owner}")
    allb = [b for b in c.boxes if b[0] in ("ink", "button")]
    for i, a in enumerate(allb):
        for b in allb[i + 1:]:
            gap_x = max(a[1], b[1]) - min(a[3], b[3])
            gap_y = max(a[2], b[2]) - min(a[4], b[4])
            if gap_x < 0 and gap_y < 0:
                problems.append(f"{name}: {a[5]} overlaps {b[5]}")
            elif gap_x < 0 and 0 <= gap_y < 4 and a[0] == b[0] == "ink" and "#" in a[5] and "#" in b[5] and a[5].split("#")[1] != b[5].split("#")[1]:
                problems.append(f"{name}: {a[5]} and {b[5]} are only {gap_y:.1f}px apart")


def draw(layout, name, sample):
    root = ET.parse(GUI / layout).getroot()
    w, h = (int(v) for v in root.attrib["size"].split())
    c = Canvas(w, h)
    lists = []
    sample_texts = sample.get("texts", {})
    for el in root:
        ident = el.get("id")
        x, y = (int(v) for v in el.get("pos", "0 0").split())
        if el.tag == "image":
            c.image(x, y, *(int(v) for v in el.get("size").split()), el.get("source"))
        elif el.tag == "text":
            tw, th = (int(v) for v in el.get("size").split())
            c.boxes.append(("pane", x, y, x + tw, y + th, ident))
            scale = float(el.get("textscale", "1"))
            t = sample_texts.get(ident) or lang(el.get("label"))
            if el.get("textalign") == "MIDDLE":
                x += (tw - width(t) * scale) / 2
            c.pane_text(x, y, tw, th, scale, t, "black", False, ident,
                        "MIDDLE_LEFT" if el.get("textalign") == "MIDDLE" else "TOP_LEFT")
        elif el.tag == "button":
            bw, bh = (int(v) for v in el.get("size").split())
            c.boxes.append(("pane", x, y, x + bw, y + bh, ident))
            c.button(x, y, bw, bh, el.get("source"), sample_texts.get(ident) or lang(el.get("label")), ident)
        elif el.tag == "list":
            lw, lh = (int(v) for v in el.get("size").split())
            box = el.find("box")
            rh = int(box.get("size").split()[1])
            c.outline(x, y, lw, lh)
            lists.append((ident, x, y, x + lw, y + lh))
            c.boxes.append(("list", x, y, x + lw, y + lh, ident))
            for i, row in enumerate(sample["lists"][ident]):
                ry = y + i * rh
                if ry + rh > y + lh + 0.5:
                    break          # BlockUI scrolls it: not drawn whole
                # the log sets its two lines itself (LedgerWindow.fillRow): the night wraps to 1 or 2 lines,
                # the result sits under it, and the pair is centred in the row
                moved = {}
                if layout == "ledger.xml":
                    pl = next(cc for cc in box if cc.get("id") == "place")
                    pscale = float(pl.get("textscale", "1"))
                    ptext, _ = fit_wrapped(row["place"][0], int(pl.get("size").split()[0]), 2, pscale, pscale)
                    n = max(1, min(2, len(split(ptext, int(int(pl.get("size").split()[0]) / pscale)))))
                    high = 9 * pscale
                    top = round((rh - (n * high + 1 + high)) / 2)
                    moved = {"place": top, "result": top + math.ceil(n * high) + 1}
                for cc in box:
                    cid = cc.get("id")
                    cx, cy = (int(v) for v in cc.get("pos").split())
                    cy = moved.get(cid, cy)
                    cw, ch = (int(v) for v in cc.get("size").split())
                    c.boxes.append(("pane", x + cx, ry + cy, x + cx + cw, ry + cy + ch, f"{ident}:{cid}#{i}"))
                    if cc.tag == "text" and cid in row:
                        text, colour, rule = row[cid]
                        scale = float(cc.get("textscale", "1"))
                        wrap = cc.get("wrap") == "true"
                        if rule[0] == "line":
                            text, scale = fit_line(text, cw, scale, rule[1])
                        elif rule[0] == "wrap":
                            text, scale = fit_wrapped(text, cw, rule[1], scale, rule[2])
                        if c.pane_text(x + cx, ry + cy, cw, ch, scale, text, colour, wrap, f"{ident}:{cid}#{i}",
                                       cc.get("textalign", "MIDDLE_LEFT")):
                            problems.append(f"{name}: {cid} of row {i} loses words in its pane")
                    elif cc.tag == "button" and cid in row:
                        c.button(x + cx, ry + cy, cw, ch, cc.get("source"), row[cid], f"{ident}:{cid}#{i}")
    verify(name, c, lists)
    path = OUT / f"2026-12-10-{name}-layout.png"
    c.img.save(path)
    print("wrote", path)


def L(t, colour, scale_rule=("none",)):
    return (t, colour, scale_rule)


def sight_row(name, where, risk, extra=None, ally=None, risk_colour="dark_gray"):
    r = {"place": L(name, "black", ("line", 0.6)), "where": L(where, "dark_gray", ("line", 0.6)),
         "risk": L(risk, risk_colour, ("line", 0.6)), "send": tr("gui.sightings.send")}
    if extra:
        r["known"] = L(extra, "dark_green", ("none",))
    if ally:
        r["ally"] = L(tr("gui.ally"), "dark_red", ("line", 0.6))
    return r


def board_mark(name, detail, heat_colour, ally=False):
    r = {"place": L(name, "black", ("line", 0.6)), "detail": L(detail, heat_colour, ("line", 0.6)),
         "unpin": tr("gui.board.unpin")}
    if ally:
        r["ally"] = L(tr("gui.ally"), "dark_red", ("line", 0.6))
    return r


def crew(name, doing, colour="dark_aqua"):
    return {"who": L(name, "black", ("line", 0.7)), "doing": L(doing, colour, ("wrap", 2, 0.6))}


def cnt(noun, n):
    return tr("count." + noun + (".one" if n == 1 else ".many"), n)


def out(kind_or_where, mins):
    return tr("gui.board.out", kind_or_where, tr("gui.board.minutes", mins))


def main():
    sight = lambda rows: {"texts": {"mode": tr("gui.sightings.mode", "rob")}, "lists": {"places": rows}}
    draw("sightings.xml", "sightings-window", sight([
        sight_row("a caravan from Oakford to Millbrook", "caravan, 2 guards - 107m NE", "watch 16 - heat 0"),
        sight_row("a caravan from Farrow to Oakford", "caravan, 3 guards - 212m W", "watch 24 - heat 0", ally=True),
        sight_row("a pigeon from Oakford to Millbrook", "pigeon - 118m NE", "watch 45 - heat 0"),
        sight_row("an eagle from Millbrook to Farrow", "eagle - 261m E", "watch 70 - heat 12"),
    ]))
    draw("sightings.xml", "sightings-window-long-names", sight([
        sight_row("a caravan from Ashworthing to Brightwater", "caravan, 12 guards - 1043m NE", "watch 100 - heat 100"),
        sight_row("a convoy from Brightwater to Ashworthing", "convoy, 4 guards - 212m W", "watch 24 - heat 44", ally=True),
        sight_row("Stonehollow Reach", "village - 1118m NW", "nobody has looked at it yet", extra="scouted, 80% fresh"),
        sight_row("an eagle from Ashworthing to Stonehollow", "eagle - 2610m SE", "watch 70 - heat 52", risk_colour="dark_red", ally=True),
        sight_row("a pigeon from Brightwater to Stonehollow", "pigeon - 118m NE", "watch 45 - heat 0"),
    ]))
    draw("board.xml", "board-window", {"lists": {
        "crew": [crew("Edric Bardolf", tr("gui.board.out", "a caravan from Oakford to Millbrook", tr("gui.board.minutes", 12)))],
        "marks": [
            board_mark("a caravan from Oakford to Millbrook", "rob - caravan, heat 6", "dark_gray"),
            board_mark("a caravan from Farrow to Oakford", "rob - caravan, heat 0", "dark_gray", ally=True),
            board_mark("an eagle from Millbrook to Farrow", "rob - eagle, heat 12", "dark_gray"),
        ]}})
    draw("board.xml", "board-window-long-names", {"lists": {
        "crew": [crew("Gwendolyn Whitfield Ashworth Thornbury",
                      tr("gui.board.out", "an eagle from Millbrook to Farrow", tr("gui.board.minutes", 59))),
                 crew("Sir Alaric Fenwick the Younger",
                      tr("gui.board.out", "a caravan from Ashworthing to Brightwater", tr("gui.board.minutes", 59)))],
        "marks": [
            board_mark("a caravan from Ashworthing to Brightwater", "rob - caravan, heat 100", "dark_red", ally=True),
            board_mark("an eagle from Stonehollow to Ashworthing", "rob - eagle, heat 35", "gold"),
            board_mark("a convoy from Brightwater to Stonehollow", "rob - convoy, heat 61", "dark_red"),
        ]}})
    ledger = lambda place, result, colour: {"place": L(place, "black", ("wrap", 2, 0.75)), "result": L(result, colour, ("line", 0.75))}
    draw("ledger.xml", "ledger-window", {"texts": {"summary": tr("gui.ledger.summary", cnt("night", 22), cnt("item", 611), cnt("time", 0))}, "lists": {"nights": [
        ledger("Day 373 - a caravan from Oakford's Colony to Ashgrove's Colony", tr("gui.ledger.result_ally", tr("outcome.spotted"), 32), "gold"),
        ledger("Day 373 - a caravan from Oakford's Colony to Ashgrove's Colony", tr("gui.ledger.result_ally", tr("outcome.empty"), 0), "dark_gray"),
        ledger("Day 351 - a convoy from Oakford's Colony to Squirrel Hollow", tr("gui.ledger.result", tr("outcome.clean"), 64), "dark_green"),
        ledger("Day 345 - Oakford's Colony", tr("gui.ledger.result_work", "sabotage", tr("outcome.clean")), "dark_green"),
        ledger("Day 315 - Village Plains", tr("gui.ledger.result", tr("outcome.clean"), 32), "dark_green"),
        ledger("Day 312 - a pigeon from Millbrook to Farrow", tr("gui.ledger.result", tr("outcome.caught"), 0), "dark_red"),
        ledger("Day 311 - an eagle from Ashworthing Reach to Stonehollow Heights", tr("gui.ledger.result_ally", tr("outcome.caught"), 0), "dark_red"),
    ]}})
    if problems:
        print("\n".join(problems))
        sys.exit(1)
    print("no overlaps, nothing cut, nothing past the paper")


main()
