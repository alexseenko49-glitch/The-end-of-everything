"""GUI textures: journal background, bow charge bar, stage icons, detector overlay."""
import numpy as np
from pixlib import *

# Journal page geometry (documented in ASSETS.md; Java may rely on these numbers)
PAGES = (13, 10, 230, 180)          # x, y, w, h of the two-page area
LEFT_PAGE = (13, 10, 115, 180)
RIGHT_PAGE = (128, 10, 115, 180)
LEFT_TEXT = (21, 18, 99, 162)       # safe text rectangle on the left page
RIGHT_TEXT = (136, 18, 99, 162)     # safe text rectangle on the right page


def journal():
    W = 256
    img = new(W)
    y, x = np.mgrid[0:W, 0:W].astype(float)
    # ---- leather cover
    cx0, cy0, cx1, cy1 = 4, 3, 251, 198
    cover = (x >= cx0) & (x <= cx1) & (y >= cy0) & (y <= cy1)
    # rounded corners
    for (ax, ay) in [(cx0, cy0), (cx1, cy0), (cx0, cy1), (cx1, cy1)]:
        for dx in range(3):
            for dy in range(3):
                if dx + dy < 2:
                    px = ax + dx if ax == cx0 else ax - dx
                    py = ay + dy if ay == cy0 else ay - dy
                    cover[py, px] = False
    n = fbm(W, 2001, ((16, 0.4), (32, 0.35), (64, 0.25)))
    g = white_noise(W, W, 2002)
    leather = ramp(n * 0.6 + g * 0.4, pal("#1f1018", "#29151f", "#331b27", "#3e2230", "#4a293a"), dither=0.6)
    img[cover] = leather[cover]
    # cover edge outline + bevel
    edge = cover & ~(np.roll(cover, 1, 0) & np.roll(cover, -1, 0) & np.roll(cover, 1, 1) & np.roll(cover, -1, 1))
    img[edge] = hexc("#0d0609")
    inner_hi = cover & ~edge & (np.roll(edge, 1, 0) | np.roll(edge, 1, 1))
    img[inner_hi] = hexc("#5a3446")
    # stitched border on the cover
    st = cover & (((x == cx0 + 3) | (x == cx1 - 3)) & (y > cy0 + 3) & (y < cy1 - 3) & (y % 4 < 2)
                  | ((y == cy0 + 3) | (y == cy1 - 3)) & (x > cx0 + 3) & (x < cx1 - 3) & (x % 4 < 2))
    img[st] = hexc("#6e4a3a")
    # ---- pages
    px0, py0, pw, ph = PAGES
    rng = np.random.default_rng(2003)
    pn = fbm(W, 2004, ((8, 0.5), (32, 0.5)))
    paper = ramp(pn * 0.5 + white_noise(W, W, 2005) * 0.5,
                 pal("#d8caa6", "#e0d3b0", "#e6dabb", "#ebe1c5", "#efe7cf"), dither=0.5)
    # stacked page edges under each page (a few px thicker than the page)
    for k, c in enumerate(["#bfb08c", "#cfc19e", "#b5a682"]):
        yy = py0 + ph + k
        img[yy, px0 + 1 + k:px0 + pw - 1 - k] = hexc(c)
    for k, c in enumerate(["#c7b993", "#b5a682"]):
        img[py0 + 2:py0 + ph, px0 - 1 - k] = hexc(c)
        img[py0 + 2:py0 + ph, px0 + pw + k] = hexc(c)
    pages = (x >= px0) & (x < px0 + pw) & (y >= py0) & (y < py0 + ph)
    img[pages] = paper[pages]
    # gutter / curvature shading toward the spine (x = 127/128)
    spine = px0 + pw / 2
    dxs = np.abs(x + 0.5 - spine)
    shade_amt = np.clip(1 - dxs / 14, 0, 1) ** 1.5
    sq = quantize_levels(shade_amt, 5, 0.6)
    gut = pages & (sq > 0)
    img[gut, :3] = img[gut, :3] * (1 - 0.32 * sq[gut, None]) + np.array([60, 40, 50]) * 0.32 * sq[gut, None]
    img[py0:py0 + ph, 127] = hexc("#8f7f63")
    img[py0:py0 + ph, 128] = hexc("#a39374")
    # outer page edge slight shade
    for xx, f in [(px0, 0.85), (px0 + pw - 1, 0.85), (px0 + 1, 0.93), (px0 + pw - 2, 0.93)]:
        img[py0:py0 + ph, xx, :3] *= f
    img[py0, px0:px0 + pw, :3] *= 0.9
    img[py0 + ph - 1, px0:px0 + pw, :3] *= 0.88
    # age spots
    for _ in range(26):
        sx, sy = rng.integers(px0 + 3, px0 + pw - 3), rng.integers(py0 + 3, py0 + ph - 3)
        if abs(sx - spine) > 8:
            img[sy, sx, :3] *= 0.93
    # ---- faint violet ink ornaments (outside safe text rects)
    ink = hexc("#6a4a8a")
    inkf = hexc("#9a86b0")
    for (tx, ty, tw, th) in (LEFT_TEXT, RIGHT_TEXT):
        mid = tx + tw // 2
        # header flourish
        for i in range(-22, 23):
            if abs(i) > 3:
                img[ty - 4, mid + i] = inkf if abs(i) > 14 else ink
        for (dx, dy) in [(0, -6), (-1, -5), (1, -5), (0, -4), (-1, -3), (1, -3), (0, -2), (-2, -4), (2, -4)]:
            img[ty + dy - 1, mid + dx] = ink
        img[ty - 5, mid] = hexc("#f6cf6a")
        # footer flourish
        for i in range(-12, 13):
            img[ty + th + 3, mid + i] = inkf if abs(i) > 6 else ink
        img[ty + th + 2, mid] = ink
        img[ty + th + 4, mid] = ink
        # corner ticks
        for (cx, cy, sx, sy) in [(tx - 4, ty - 4, 1, 1), (tx + tw + 3, ty - 4, -1, 1),
                                 (tx - 4, ty + th + 3, 1, -1), (tx + tw + 3, ty + th + 3, -1, -1)]:
            for k in range(4):
                img[cy, cx + sx * k] = inkf
                img[cy + sy * k, cx] = inkf
    # ---- gold corner fittings on the cover
    fit = ["GGGGG", "GYYG.", "GYG..", "GG...", "G...."]
    for (ax, ay, fx, fy) in [(cx0, cy0, 1, 1), (cx1, cy0, -1, 1), (cx0, cy1, 1, -1), (cx1, cy1, -1, -1)]:
        for j, row in enumerate(fit):
            for i, ch in enumerate(row):
                if ch != ".":
                    px, py = ax + fx * (i + 1), ay + fy * (j + 1)
                    if not pages[py, px]:
                        img[py, px] = hexc("#e0ab3e") if ch == "G" else hexc("#fff0b8")
    # ---- violet bookmark ribbon from the top of the right page
    rx = 222
    for yy in range(py0 + ph - 1, cy1 + 12):
        for dx in range(4):
            c = ["#3a1a5c", "#7638b0", "#9b58d6", "#552785"][dx]
            if (dx in (1, 2)) and yy > cy1 + 9:
                continue  # forked tail
            img[yy, rx + dx] = hexc(c)
    img[py0 + ph - 1, rx:rx + 4, :3] *= 0.6
    # small white-hole emblem stitched on the ribbon
    img[cy1 + 4, rx + 1] = hexc("#fff6d6")
    img[cy1 + 4, rx + 2] = hexc("#f6cf6a")
    img[cy1 + 5, rx + 1] = hexc("#f6cf6a")
    img[cy1 + 5, rx + 2] = hexc("#b9822a")
    save(img, "gui/journal.png")


def charge_bar():
    W, H = 128, 16
    img = new(W, H)
    rng = np.random.default_rng(2100)
    for row in (0, 1):
        oy = row * 8
        # outer frame: dark outline with gold rails
        for xx in range(3, W - 3):
            img[oy + 0, xx] = hexc("#140a18")
            img[oy + 1, xx] = hexc("#c99a3c") if xx % 8 else hexc("#fff0b8")
            img[oy + 6, xx] = hexc("#8a5a1c")
            img[oy + 7, xx] = hexc("#140a18")
        # channel
        for yy in range(2, 6):
            for xx in range(4, W - 4):
                if row == 0:
                    c = hexc("#120820") if yy in (2, 5) else hexc("#1c0f2e")
                    if rng.random() < 0.03:
                        c = hexc("#6a5a8a")
                else:
                    t = (xx - 4) / (W - 9)
                    base = lerp_pal([t], [(0, hexc("#1f8fa8")), (0.5, hexc("#7ff0ff")), (0.85, hexc("#fff6d6")),
                                          (1, hexc("#f6cf6a"))])[0]
                    pulse = 1.0 + 0.18 * np.sin(xx * 0.6)
                    k = {2: 0.75, 3: 1.15, 4: 1.0, 5: 0.7}[yy]
                    c = (*np.minimum(255, base * k * pulse), 255)
                    if yy == 3 and xx % 11 == 0:
                        c = hexc("#ffffff")
                img[oy + yy, xx] = c
        # ornate diamond end caps
        cap = ["..O.", ".OGO", "OGYG", "GYWY", "GYWY", "OGYG", ".OGO", "..O."]
        capc = {"O": hexc("#140a18"), "G": hexc("#b9822a"), "Y": hexc("#f6cf6a"),
                "W": hexc("#fffef6") if row else hexc("#9d58d4")}
        for j, r in enumerate(cap):
            for i, ch in enumerate(r):
                if ch != ".":
                    img[oy + j, i] = capc[ch]
                    img[oy + j, W - 1 - i] = capc[ch]
        # quarter tick marks
        for q in (1, 2, 3):
            xx = 4 + q * (W - 8) // 4
            img[oy + 1, xx] = hexc("#fffef6")
            img[oy + 6, xx] = hexc("#f6cf6a")
    save(img, "gui/bow_charge_bar.png")


NUMERALS = {
    1: ["###", ".#.", ".#.", ".#.", ".#.", ".#.", "###"],
    2: ["#####", ".#.#.", ".#.#.", ".#.#.", ".#.#.", ".#.#.", "#####"],
    3: ["#######", ".#.#.#.", ".#.#.#.", ".#.#.#.", ".#.#.#.", ".#.#.#.", "#######"],
    4: ["###.#...#", ".#..#...#", ".#..#...#", ".#...#.#.", ".#...#.#.", ".#...#.#.", "###...#.."],
    5: ["#...#", "#...#", "#...#", ".#.#.", ".#.#.", ".#.#.", "..#.."],
    6: ["#...#.###", "#...#..#.", "#...#..#.", ".#.#...#.", ".#.#...#.", ".#.#...#.", "..#...###"],
}
STAGE_COLS = {
    1: ("#2a1446", "#7a52c0", "#c4a6f5"),
    2: ("#3a0c50", "#c23fb8", "#ffb2f0"),
    3: ("#3a1020", "#d4552e", "#ffe0a0"),
    4: ("#3a0808", "#e0401c", "#fff0b0"),
    5: ("#2a1450", "#d6b4ff", "#ffffff"),
    6: ("#0f3a4f", "#7ff0ff", "#ffffff"),
}


def stage_icons():
    img = new(96, 16)
    r, th = polar(16)
    for s in range(1, 7):
        ox = (s - 1) * 16
        dark, mid, hi = STAGE_COLS[s]
        cell = new(16)
        disc = r < 7.3
        q = quantize_levels(np.clip(1 - r / 7.3, 0, 1), 4, 0.5)
        rgb = lerp_pal(q, [(0, hexc("#0a0510")), (1, hexc(dark))])
        cell[disc, :3] = rgb[disc]
        cell[disc, 3] = 255
        ring = (r >= 6.2) & (r < 7.3)
        cell[ring] = hexc(mid)
        cell[(r >= 6.2) & (r < 7.3) & (th < -0.6) & (th > -2.6)] = hexc(hi)
        cell = outline(cell, hexc("#05020a"))
        # rays for the upper stages
        if s >= 4:
            for k in range(8 if s < 6 else 12):
                a = k / (8 if s < 6 else 12) * 2 * np.pi
                px, py = int(round(7.5 + np.cos(a) * 7.6)), int(round(7.5 + np.sin(a) * 7.6))
                if 0 <= px < 16 and 0 <= py < 16 and cell[py, px, 3] == 0:
                    cell[py, px] = hexc(hi, 200)
        glyph = NUMERALS[s]
        gw = len(glyph[0])
        gx = (16 - gw) // 2
        gy = 4
        for j, row in enumerate(glyph):
            for i, ch in enumerate(row):
                if ch == "#":
                    cell[gy + j, gx + i] = hexc(hi)
                    if cell[gy + j + 1, gx + i, 3] and (j + 1 >= len(glyph) or glyph[j + 1][i] != "#"):
                        cell[gy + j + 1, gx + i] = hexc("#05020a")
        img[:, ox:ox + 16] = cell
    save(img, "gui/stage_icons.png")


def detector_overlay():
    S = 64
    r, th = polar(S)
    img = new(S)

    def paint(mask, col, a):
        img[mask] = (*hexc(col)[:3], 255 * a)

    paint((r > 2.5) & (r < 30.5), "#1a0c2a", 0.35)            # tinted glass
    # sweep wedge (trailing behind angle -pi/2 .. clockwise)
    sweep_a = (th + np.pi / 2) % (2 * np.pi)
    wedge = (r < 29.5) & (sweep_a < 1.2)
    wq = quantize_levels(np.clip(1 - sweep_a / 1.2, 0, 1), 5, 0.6)
    img[wedge, :3] = lerp_pal(wq[wedge], [(0, hexc("#3a1a5c")), (1, hexc("#b56cf0"))])
    img[wedge, 3] = 90 + wq[wedge] * 120
    paint((r > 29.5) & (r < 31.5), "#9d58d4", 0.95)            # outer ring
    paint((r > 28.6) & (r <= 29.5), "#2a1240", 0.9)
    paint((r > 19.4) & (r < 20.4), "#7e3fb2", 0.55)            # range rings
    paint((r > 9.4) & (r < 10.4), "#7e3fb2", 0.45)
    for k in range(24):
        a = k / 24 * 2 * np.pi
        ln = 4 if k % 6 == 0 else (2.5 if k % 2 == 0 else 1.5)
        for t in np.arange(31.5 - ln, 31.6, 0.3):
            px, py = int(round(31.5 + np.cos(a) * t)), int(round(31.5 + np.sin(a) * t))
            img[py, px] = hexc("#e0b4ff") if k % 6 == 0 else hexc("#bf80ee", 220)
    # crosshair
    for t in range(3, 29):
        if t % 2 == 0:
            for (px, py) in [(31, 31 - t), (32, 32 + t), (31 - t, 32), (32 + t, 31)]:
                img[py, px] = hexc("#7e3fb2", 150)
    # sweep leading edge line
    for t in np.arange(0, 29.5, 0.4):
        img[int(round(31.5 - t)), 32] = hexc("#f0d6ff")
    # top marker triangle
    for j, w in enumerate([5, 3, 1]):
        for i in range(w):
            img[j, 32 - w // 2 + i - (0 if w > 1 else 0)] = hexc("#7ff0ff")
    # centre
    for (dx, dy, c) in [(0, 0, "#ffffff"), (1, 0, "#e0b4ff"), (0, 1, "#e0b4ff"), (1, 1, "#ffffff")]:
        img[31 + dy, 31 + dx] = hexc(c)
    # anomaly blips
    for (bx, by) in [(44, 18), (19, 41)]:
        img[by, bx] = hexc("#ff8af0")
        for (a, b) in [(1, 0), (-1, 0), (0, 1), (0, -1)]:
            img[by + b, bx + a] = hexc("#b04ab8", 200)
    save(img, "gui/detector_overlay.png")


def build():
    journal()
    charge_bar()
    stage_icons()
    detector_overlay()


if __name__ == "__main__":
    build()
