"""Item textures (16x16)."""
import numpy as np
from pixlib import *

S = 16

# ---------------------------------------------------------------- white hole shard
SHARD = [
    "................",
    ".............O..",
    "............OWO.",
    "...........OWYO.",
    "..........OWWGO.",
    ".........OWWYGO.",
    "........OWWYGDO.",
    ".......OWWYGGDO.",
    "......OWWYYGDO..",
    "..O..OYWYYGGDO..",
    ".OWO.OYYYGGDO...",
    ".OYGOOCYYGDO....",
    "..OGDOcCYGDO....",
    "...OOOccCDO.....",
    ".....OOOOO......",
    "................",
]
SHARD_C = {
    "O": hexc("#5a3a12"), "D": hexc("#b9822a"), "G": hexc("#f0bf52"), "Y": hexc("#ffe9a6"),
    "W": hexc("#fffef6"), "C": hexc("#9ff6ff"), "c": hexc("#3fb4d6"),
}


def white_hole_shard():
    base = charmap(SHARD, SHARD_C)
    frames = []
    N = 10
    for f in range(N):
        img = base.copy()
        if f > 0:
            # glint travels from the base up to the tip along the shard (x - y axis)
            pos = -12 + f * 3.2
            for y in range(S):
                for x in range(S):
                    if img[y, x, 3] and SHARD[y][x] not in "O":
                        d = abs((x - y) - pos)
                        if d < 0.8:
                            img[y, x] = hexc("#ffffff")
                        elif d < 1.8:
                            img[y, x, :3] = np.minimum(255, img[y, x, :3] * 1.1 + 40)
        if f in (7, 8):
            # star twinkle at the tip
            img[2, 13] = hexc("#ffffff")
            img[0, 13] = hexc("#fff3c4", 200)
            img[1, 14] = hexc("#fff3c4", 200)
            if f == 7:
                img[1, 12] = hexc("#fff3c4", 200)
                img[2, 15] = hexc("#fff3c4", 140)
        frames.append(img)
    save_strip(frames, "item/white_hole_shard.png")
    return N


# ---------------------------------------------------------------- white hole core
def white_hole_core():
    img = new(S)
    r, th = polar(S, 7.5, 7.5)
    sphere = r < 4.6
    glow = lerp_pal(r / 4.6, [(0, hexc("#ffffff")), (0.45, hexc("#fffbe6")), (0.7, hexc("#ffe9a6")),
                              (0.9, hexc("#f6cf6a")), (1.0, hexc("#9ff6ff"))])
    q = quantize_levels(1 - r / 4.6, 5, 0.6)
    glow = lerp_pal(1 - q, [(0, hexc("#ffffff")), (0.35, hexc("#fffbe6")), (0.6, hexc("#ffe9a6")),
                            (0.8, hexc("#f6cf6a")), (1.0, hexc("#7fe6f5"))])
    img[sphere, :3] = glow[sphere]
    img[sphere, 3] = 255
    # cage: gold frame bars
    CAGE = [
        "................",
        "......OOOO......",
        "....OOGYYGOO....",
        "...OGDO..ODGO...",
        "...OD......DO...",
        "..OG........GO..",
        "..OD........DO..",
        "..OG...ff...GO..",
        "..OD...ff...DO..",
        "..OG........GO..",
        "..OD........DO..",
        "...OD......DO...",
        "...OGDO..ODGO...",
        "....OOGYYGOO....",
        "......OOOO......",
        "................",
    ]
    cc = {"O": hexc("#4a2d0e"), "D": hexc("#a87420"), "G": hexc("#e3ac3c"), "Y": hexc("#ffe08a"),
          "f": hexc("#ffffff")}
    img = charmap(CAGE, cc, img)
    # front bars crossing the sphere (vertical + horizontal band)
    for y in range(3, 13):
        if img[y, 7, 3]:
            img[y, 7] = hexc("#c98f2e") if y % 3 else hexc("#ffe08a")
    for x in range(4, 12):
        if x != 7:
            img[8, x] = hexc("#d39a34") if x % 2 else hexc("#a87420")
    img[8, 7] = hexc("#ffe9a6")
    # light leaking specular
    img[5, 5] = hexc("#ffffff")
    img[5, 6] = hexc("#ffffff")
    img[6, 5] = hexc("#ffffff")
    # cyan glints at cage rivets
    for (x, y) in [(2, 7), (13, 8), (7, 1), (8, 14)]:
        img[y, x] = hexc("#7ff0ff")
    save(img, "item/white_hole_core.png")


# ---------------------------------------------------------------- void essence
def void_essence():
    img = new(S)
    y, x = np.mgrid[0:S, 0:S].astype(float)
    cx, cy, R = 7.5, 9.6, 4.9
    r = np.hypot(x - cx, y - cy)
    drop = r < R
    # tapered tip pointing up (swirl tail)
    for yy in range(2, 8):
        half = (yy - 1.6) / 6.0 * 3.4
        tilt = (8 - yy) * 0.35
        drop[yy] |= np.abs(x[yy] - (cx + tilt)) < half
    th = np.arctan2(y - cy, x - cx)
    swirl = 0.5 + 0.5 * np.sin(th * 2 + r * 1.3)
    shade_v = 0.55 * swirl + 0.45 * (1 - np.clip(np.hypot(x - 5.5, y - 7.5) / 7, 0, 1))
    pal_v = pal("#170824", "#26113d", "#3a1a5c", "#552785", "#7638b0", "#9b58d6", "#c590f2")
    body = ramp(shade_v, pal_v, dither=0.6)
    img[drop] = body[drop]
    img = outline(img, hexc("#0b0412"))
    # bright swirl highlight + specular
    for (px, py, c) in [(5, 7, "#e7c8ff"), (5, 8, "#c590f2"), (6, 6, "#c590f2"), (9, 12, "#7638b0"),
                        (10, 11, "#9b58d6"), (4, 10, "#552785")]:
        img[py, px] = hexc(c)
    # tiny void core
    img[10, 8] = hexc("#05020a")
    img[10, 7] = hexc("#0d0616")
    img[9, 8] = hexc("#0d0616")
    # stray wisps
    img[1, 11] = hexc("#7638b0", 200)
    img[3, 13] = hexc("#552785", 160)
    save(img, "item/void_essence.png")


# ---------------------------------------------------------------- anomaly detector
def anomaly_detector():
    img = new(S)
    r, th = polar(S, 7.5, 8.5)
    case = r < 6.6
    img[case] = hexc("#3a3346")
    # metal rim shading (lit from top-left)
    y, x = np.mgrid[0:S, 0:S].astype(float)
    lit = -((x - 7.5) + (y - 8.5)) / 9
    rim = case & (r >= 5.0)
    rimcol = ramp(0.5 + lit * 0.6, pal("#1a1422", "#2a2236", "#3d3350", "#574a70", "#7a6c96"), dither=0.5)
    img[rim] = rimcol[rim]
    screen = r < 5.0
    q = quantize_levels(1 - r / 5.0, 4, 0.5)
    sc = lerp_pal(q, [(0, hexc("#12061f")), (0.5, hexc("#241038")), (1, hexc("#3b1a5c"))])
    img[screen, :3] = sc[screen]
    img[screen, 3] = 255
    # radar ring + crosshair dots on the screen
    ring = (r > 2.6) & (r < 3.3)
    img[ring] = hexc("#4f2580")
    for (px, py) in [(7, 4), (8, 4), (3, 8), (12, 9), (7, 12), (8, 12)]:
        img[py, px] = hexc("#5c2e94")
    # anomaly blip
    img[5, 10] = hexc("#ff8af0")
    img[5, 11] = hexc("#b04ab8")
    # needle from centre to upper-right in violet, tail lower-left dark
    img = outline(img, hexc("#0e0b14"))
    for (px, py, c) in [(8, 8, "#f0d6ff"), (9, 7, "#e8c4ff"), (10, 6, "#d9a4ff"), (11, 5, "#ff8af0"),
                        (9, 8, "#9d58d4"), (10, 7, "#7e3fb2"), (12, 4, "#ffd0fa"),
                        (7, 9, "#8a7fa0"), (6, 10, "#6a6080"), (5, 11, "#4a4258")]:
        img[py, px] = hexc(c)
    img[8, 7] = hexc("#c8bedb")  # pivot
    # top knob / lanyard loop
    for (px, py, c) in [(7, 0, "#4a4258"), (8, 0, "#4a4258"), (6, 1, "#2f2939"), (9, 1, "#2f2939"),
                        (7, 1, "#0e0b14"), (8, 1, "#0e0b14")]:
        img[py, px] = hexc(c)
    # glass glare
    img[5, 5] = hexc("#8a6fb0")
    img[6, 4] = hexc("#6b4f92")
    save(img, "item/anomaly_detector.png")


# ---------------------------------------------------------------- anomaly journal
JOURNAL = [
    "................",
    "..OOOOOOOOOOOO..",
    ".OsSLLLLLLLLLmO.",
    ".OsSLlllllllLLpO",
    ".OsSLl..gg..lLpO",
    ".OsSLl.gwwg.lLpO",
    ".OsSL.gwWWwg.LpO",
    ".OsSL.gwWWwg.LpO",
    ".OsSLl.gwwg.lLpO",
    ".OsSLl..gg..lLpO",
    ".OsSLlllllllLLpO",
    ".OsSLLLLLLLLLLpO",
    ".OsSLLLLLLLLLmpO",
    ".OOsSSSSSSSSSSPO",
    "..OOOOOOOOOOOOO.",
    "................",
]


def anomaly_journal():
    cols = {
        "O": hexc("#120a10"), "s": hexc("#4a2e3a"), "S": hexc("#2a1820"), "L": hexc("#3b2230"),
        "l": hexc("#4a2c3d"), "m": hexc("#c99a3c"), "p": hexc("#e8dcc0"), "P": hexc("#b8a88a"),
        "g": hexc("#b9822a"), "w": hexc("#ffe9a6"), "W": hexc("#ffffff"),
    }
    img = charmap(JOURNAL, cols)
    # leather wear: mottled pixels on the cover
    rng = np.random.default_rng(701)
    for y in range(2, 13):
        for x in range(4, 14):
            if JOURNAL[y][x] in "Ll" and rng.random() < 0.22:
                img[y, x] = hexc("#2c1824") if rng.random() < 0.6 else hexc("#55344a")
    # page lines on the edge
    for y in range(3, 13):
        if y % 2 == 0:
            img[y, 14] = hexc("#cfc2a4")
    # emblem: empty spaces inside the frame stay leather
    for y in range(S):
        for x in range(S):
            if JOURNAL[y][x] == "." and 4 <= x <= 12 and 3 <= y <= 10:
                img[y, x] = hexc("#341d2a")
    # cyan corona rays around the emblem
    for (x, y) in [(9, 3), (6, 3)]:
        img[y, x] = hexc("#4a2c3d")
    img[4, 5] = hexc("#3fb4d6")
    img[9, 11] = hexc("#3fb4d6")
    img[4, 11] = hexc("#f6cf6a")
    img[9, 5] = hexc("#f6cf6a")
    # spine bands
    for y in (3, 7, 11):
        img[y, 2] = hexc("#c99a3c")
    save(img, "item/anomaly_journal.png")


# ---------------------------------------------------------------- white hole bow
def bow_frame(H, tipin, pull, arrow):
    """Draw the bow along the bottom-left -> top-right diagonal, bulging to the top-left."""
    img = new(S)
    A = np.array([1.5 + tipin, 14.5 - tipin])
    B = np.array([14.5 - tipin, 1.5 + tipin])
    L = np.linalg.norm(B - A)
    u = (B - A) / L
    nrm = np.array([-1.0, -1.0]) / np.sqrt(2)
    lim_o = hexc("#fffef6")
    lim_m = hexc("#f6cf6a")
    lim_d = hexc("#b9822a")
    edge = hexc("#5a3a12")
    pts = []
    for s in np.linspace(-1, 1, 400):
        t = (s + 1) / 2
        P = A + u * L * t + nrm * H * (1 - s * s)
        pts.append((s, P))
    # dark backing / inner (toward string) edge
    for s, P in pts:
        q = P - nrm * 0.9
        put(img, round(q[0] - 0.5), round(q[1] - 0.5), edge)
    for s, P in pts:
        put(img, round(P[0] - 0.5), round(P[1] - 0.5), lim_d if abs(s) > 0.75 else lim_m)
    for s, P in pts:
        q = P + nrm * 0.8
        if abs(s) < 0.92:
            put(img, round(q[0] - 0.5), round(q[1] - 0.5), lim_o if abs(s) < 0.6 else lim_m)
    # tips: curled gold ends
    for P in (A, B):
        put(img, round(P[0] - 0.5), round(P[1] - 0.5), hexc("#e0ab3e"))
    # grip with glowing core
    G = A + u * L * 0.5 + nrm * H
    gx, gy = int(round(G[0] - 0.5)), int(round(G[1] - 0.5))
    for (dx, dy, c) in [(0, 0, "#ffffff"), (1, 0, "#7ff0ff"), (0, 1, "#7ff0ff"), (1, 1, "#3fc6e0"),
                        (-1, 0, "#2b1a0a"), (0, -1, "#2b1a0a"), (2, 1, "#2b1a0a"), (1, 2, "#2b1a0a"),
                        (-1, -1, "#9ff6ff"), (2, 2, "#13607a")]:
        put(img, gx + dx, gy + dy, hexc(c))
    # string (drawn under arrow, over nothing)
    N = A + u * L * 0.5 - nrm * pull
    strc = hexc("#c8fbff")
    for (P0, P1) in ((A, N), (N, B)):
        for t in np.linspace(0, 1, 60):
            P = P0 + (P1 - P0) * t
            xx, yy = int(round(P[0] - 0.5)), int(round(P[1] - 0.5))
            if img[yy, xx, 3] == 0:
                put(img, xx, yy, strc)
    if arrow:
        # energy arrow: nock at N, head beyond the grip
        head = N + nrm * (pull + H + 3.2)
        for t in np.linspace(0, 1, 80):
            P = N + (head - N) * t
            xx, yy = int(round(P[0] - 0.5)), int(round(P[1] - 0.5))
            if t > 0.9:
                put(img, xx, yy, hexc("#ffffff"))
            elif t > 0.25:
                if not (abs(xx - gx) <= 1 and abs(yy - gy) <= 1):
                    put(img, xx, yy, hexc("#7ff0ff"))
            else:
                put(img, xx, yy, hexc("#3fc6e0"))
        hx, hy = int(round(head[0] - 0.5)), int(round(head[1] - 0.5))
        put(img, hx + 1, hy, hexc("#9ff6ff"))
        put(img, hx, hy + 1, hexc("#9ff6ff"))
        nx, ny = int(round(N[0] - 0.5)), int(round(N[1] - 0.5))
        put(img, nx + 1, ny, hexc("#13607a"))
        put(img, nx, ny + 1, hexc("#13607a"))
    return img


def white_hole_bow():
    save(bow_frame(4.3, 0.0, 0.0, False), "item/white_hole_bow.png")
    save(bow_frame(4.6, 0.3, 1.5, True), "item/white_hole_bow_pulling_0.png")
    save(bow_frame(5.0, 0.6, 2.5, True), "item/white_hole_bow_pulling_1.png")
    save(bow_frame(5.3, 0.9, 3.4, True), "item/white_hole_bow_pulling_2.png")


def build():
    white_hole_shard()
    white_hole_core()
    void_essence()
    anomaly_detector()
    anomaly_journal()
    white_hole_bow()


if __name__ == "__main__":
    build()
