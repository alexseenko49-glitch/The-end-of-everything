"""Block textures (16x16, tileable)."""
import numpy as np
from pixlib import *

S = 16


def wrap_put(arr, x, y, col):
    arr[y % S, x % S] = col


def random_walk_veins(seed, count, length):
    rng = np.random.default_rng(seed)
    paths = []
    for _ in range(count):
        x, y = rng.integers(0, S, 2)
        ang = rng.random() * 2 * np.pi
        pts = []
        fx, fy = float(x), float(y)
        for _ in range(length):
            pts.append((int(round(fx)) % S, int(round(fy)) % S))
            ang += rng.normal(0, 0.55)
            fx += np.cos(ang)
            fy += np.sin(ang)
        paths.append(pts)
    return paths


def neighbours(x, y, diag=False):
    d = [(1, 0), (-1, 0), (0, 1), (0, -1)]
    if diag:
        d += [(1, 1), (-1, -1), (1, -1), (-1, 1)]
    return [((x + a) % S, (y + b) % S) for a, b in d]


# ---------------------------------------------------------------- void stone
def void_stone():
    stone = pal("#1d1922", "#26212d", "#302a38", "#3a3343", "#453d4f", "#51485c")
    n = fbm(S, 101, ((4, 0.55), (8, 0.3), (16, 0.15)))
    g = white_noise(S, S, 102)
    v = n * 0.65 + g * 0.35
    img = ramp(v, stone, dither=0.6)
    # dark corrupted pockets
    pk = fbm(S, 103, ((3, 0.7), (6, 0.3)))
    img[pk > 0.86] = hexc("#120c18")
    img[(pk > 0.78) & (pk <= 0.86)] = hexc("#1a1222")
    # veins: halo first, then glowing core
    paths = random_walk_veins(104, 5, 7)
    halo = hexc("#2a1240")
    for p in paths:
        for (x, y) in p:
            for (a, b) in neighbours(x, y):
                if img[b, a][0] > 0x22:
                    img[b, a] = halo
    core = [hexc("#4a226e"), hexc("#622e8e"), hexc("#7e3fb2"), hexc("#9d58d4")]
    rng = np.random.default_rng(105)
    for p in paths:
        L = len(p)
        for i, (x, y) in enumerate(p):
            t = np.sin(np.pi * i / (L - 1))
            k = int(np.clip(t * 3.2 + rng.normal(0, 0.4), 0, 3))
            img[y, x] = core[k]
    # a couple of brightest ember pixels
    for (x, y) in [paths[0][4], paths[2][3], paths[4][4]]:
        img[y, x] = hexc("#c993f5")
    save(img, "block/void_stone.png")


# ---------------------------------------------------------------- ancient seal
OBS = pal("#07040b", "#0d0814", "#140c1f", "#1c112b", "#251738", "#2f1e47")


def obsidian_base(seed):
    n = fbm(S, seed, ((4, 0.5), (8, 0.35), (16, 0.15)))
    g = white_noise(S, S, seed + 1)
    img = ramp(n * 0.7 + g * 0.3, OBS, dither=0.7)
    # glassy sheen flecks like vanilla obsidian
    rng = np.random.default_rng(seed + 2)
    for _ in range(6):
        x, y = rng.integers(0, S, 2)
        img[y, x] = hexc("#3b2a5a")
        if rng.random() < 0.5:
            img[y, (x + 1) % S] = hexc("#2f1e47")
    return img


def bevel(img, light="#2c2040", dark="#030206", inner_light=None, inner_dark=None):
    L, D = hexc(light), hexc(dark)
    img[0, :] = L
    img[:, 0] = L
    img[S - 1, :] = D
    img[:, S - 1] = D
    img[0, S - 1] = hexc("#1a1226")
    img[S - 1, 0] = hexc("#1a1226")
    if inner_light:
        il, idk = hexc(inner_light), hexc(inner_dark)
        img[1, 1:S - 1] = idk  # recessed inner edge: shadow at top/left inside
        img[1:S - 1, 1] = idk
        img[S - 2, 2:S - 1] = il
        img[2:S - 1, S - 2] = il
    return img


def glow_glyph(img, mask, x0, y0, bright, halo, accent=None, accent_cells=()):
    h = len(mask)
    w = len(mask[0])
    pts = [(x0 + x, y0 + y) for y in range(h) for x in range(w) if mask[y][x] == "#"]
    sp = set(pts)
    for (x, y) in pts:
        for (a, b) in neighbours(x, y, diag=False):
            if (a, b) not in sp:
                img[b, a] = halo
    for (x, y) in pts:
        img[y, x] = bright
    for (x, y) in accent_cells:
        img[y0 + y, x0 + x] = accent
    return img


SIDE_RUNE = [
    "#........#",
    "##......##",
    ".#.####.#.",
    ".##....##.",
    "..#.##.#..",
    "..#.##.#..",
    ".##....##.",
    ".#.####.#.",
    "##......##",
    "#........#",
]


def ancient_seal_side():
    img = obsidian_base(201)
    img = bevel(img, inner_light="#2a1c3e", inner_dark="#040207")
    # corner studs
    for (x, y) in [(2, 7), (13, 8)]:
        img[y, x] = hexc("#4a226e")
    glow_glyph(img, SIDE_RUNE, 3, 3, hexc("#a462e0"), hexc("#25103c"),
               accent=hexc("#ecd0ff"), accent_cells=[(4, 4), (5, 5)])
    # chipped edge damage
    img[0, 6] = hexc("#140c1f")
    img[15, 10] = hexc("#251738")
    img[9, 0] = hexc("#1c112b")
    save(img, "block/ancient_seal_side.png")


def ancient_seal_bottom():
    img = obsidian_base(211)
    img = bevel(img)
    # cracks
    crack = [(4, 2), (5, 3), (5, 4), (6, 5), (7, 5), (8, 6), (8, 7), (9, 8), (10, 8), (11, 9),
             (11, 10), (12, 11), (8, 8), (7, 9), (7, 10), (6, 11)]
    for (x, y) in crack:
        img[y, x] = hexc("#020104")
        if img[y, x + 1][0] < 0x30:
            img[y, x + 1] = hexc("#2a1c3e")
    # faint dormant rune dot in the middle
    for (x, y) in [(7, 7), (8, 7), (7, 8)]:
        img[y, x] = hexc("#3a1a58")
    save(img, "block/ancient_seal_bottom.png")


EYE = [
    "..####..",
    ".#....#.",
    "#..##..#",
    ".#....#.",
    "..####..",
]


def ancient_seal_top():
    frames = []
    N = 16
    base = obsidian_base(221)
    base = bevel(base, inner_light="#2a1c3e", inner_dark="#040207")
    r, th = polar(S, 7.5, 7.5)
    ring = (r > 5.3) & (r < 6.4)
    # ring of carved grooves
    base[ring] = hexc("#050309")
    # rune ticks on the ring (12 positions)
    ticks = []
    for k in range(12):
        a = k / 12 * 2 * np.pi - np.pi / 2
        ticks.append((int(round(7.5 + np.cos(a) * 5.9)), int(round(7.5 + np.sin(a) * 5.9))))
    for f in range(N):
        t = 0.5 + 0.5 * np.sin(2 * np.pi * f / N)  # slow pulse
        img = base.copy()
        bright = lerp_pal([t], [(0, hexc("#5a2a86")), (1, hexc("#c58af2"))])[0]
        halo = lerp_pal([t], [(0, hexc("#1c0d2c")), (1, hexc("#3d1b5e"))])[0]
        bright = (*bright, 255)
        halo = (*halo, 255)
        # ticks; one travelling brighter tick
        hot = f * 12 // N
        for i, (x, y) in enumerate(ticks):
            d = min((i - hot) % 12, (hot - i) % 12)
            if d == 0:
                img[y, x] = hexc("#f0d6ff")
            elif d == 1:
                img[y, x] = hexc("#b170ea")
            else:
                img[y, x] = bright
        # inner sigil circle (dim carved)
        inner = (r > 3.6) & (r < 4.4)
        img[inner] = halo
        # sealed eye
        glow_glyph(img, EYE, 4, 6, bright, halo)
        pupil = lerp_pal([t], [(0, hexc("#9d58d4")), (1, hexc("#ffffff"))])[0]
        img[8, 7] = (*pupil, 255)
        img[8, 8] = (*pupil, 255)
        # seal bar across the eye (it is sealed shut): dark iron-like stroke
        for x in range(3, 13):
            if img[8, x][0] < 0x60 or x in (3, 12):
                img[8, x] = hexc("#0a0610") if x not in (3, 12) else hexc("#3a2b52")
        img[8, 7] = (*pupil, 255)
        img[8, 8] = (*pupil, 255)
        frames.append(img)
    save_strip(frames, "block/ancient_seal_top.png")
    return N


# ---------------------------------------------------------------- corrupted dirt
DIRT = pal("#22171f", "#2f2029", "#3d2a35", "#4b3542", "#5a4150")
DEADGRASS = pal("#3f3848", "#4d4556", "#5c5366", "#6b6177", "#7a7088", "#8b8199")


def dirt_img(seed):
    n = fbm(S, seed, ((4, 0.5), (8, 0.5)))
    g = white_noise(S, S, seed + 1)
    img = ramp(n * 0.45 + g * 0.55, DIRT, dither=0.5)
    rng = np.random.default_rng(seed + 2)
    for _ in range(7):
        x, y = rng.integers(0, S, 2)
        img[y, x] = hexc("#120a14")
    for _ in range(3):
        x, y = rng.integers(0, S, 2)
        img[y, x] = hexc("#6a3a7e")
    # little pebbles like vanilla dirt
    for _ in range(3):
        x, y = rng.integers(0, S - 1, 2)
        img[y, x] = hexc("#655060")
        img[y + 1, x] = hexc("#3d2a35")
    return img


def corrupted_dirt():
    save(dirt_img(301), "block/corrupted_dirt.png")


def void_patch(img, cx, cy, rad, rng):
    for y in range(S):
        for x in range(S):
            dx = min(abs(x - cx), S - abs(x - cx))
            dy = min(abs(y - cy), S - abs(y - cy))
            d = np.hypot(dx, dy) + rng.normal(0, 0.25)
            if d < rad - 0.9:
                img[y, x] = hexc("#07040c") if (x + y) % 5 else hexc("#1a0c2a")
            elif d < rad:
                img[y, x] = hexc("#36184f")
            elif d < rad + 0.7 and rng.random() < 0.6:
                img[y, x] = hexc("#4a3a5c")


def corrupted_dirt_top():
    n = fbm(S, 311, ((4, 0.4), (8, 0.6)))
    g = white_noise(S, S, 312)
    img = ramp(n * 0.35 + g * 0.65, DEADGRASS, dither=0.4)
    rng = np.random.default_rng(313)
    void_patch(img, 4, 11, 2.3, rng)
    void_patch(img, 12, 3, 1.6, rng)
    # dead pale tips
    for _ in range(6):
        x, y = rng.integers(0, S, 2)
        if img[y, x][0] > 0x50:
            img[y, x] = hexc("#a59cb2")
    # violet spore glints
    for (x, y) in [(13, 12), (7, 6)]:
        img[y, x] = hexc("#9d58d4")
    save(img, "block/corrupted_dirt_top.png")


def corrupted_dirt_side():
    img = dirt_img(321)
    rng = np.random.default_rng(322)
    g = white_noise(S, S, 323)
    top = ramp(g, DEADGRASS[1:], dither=0.4)
    depth = [3, 4, 3, 2, 3, 4, 5, 4, 3, 3, 2, 3, 4, 3, 2, 3]
    for x in range(S):
        for y in range(depth[x]):
            img[y, x] = top[y, x]
        # shadow pixel under the overhang
        img[depth[x], x] = hexc("#2a1f30") if depth[x] < S else img[depth[x], x]
    # corrupted drip running down (void leaking into soil)
    for (x, y) in [(6, 5), (6, 6), (7, 7), (7, 8), (7, 9), (12, 4), (12, 5)]:
        img[y, x] = hexc("#1a0c2a")
    img[9, 7] = hexc("#622e8e")
    img[5, 12] = hexc("#4a226e")
    save(img, "block/corrupted_dirt_side.png")


# ---------------------------------------------------------------- anomalous crystal
def voronoi(seed, count):
    rng = np.random.default_rng(seed)
    pts = rng.random((count, 2)) * S
    y, x = np.mgrid[0:S, 0:S].astype(float) + 0.5
    ds = []
    for (px, py) in pts:
        dx = np.abs(x - px)
        dx = np.minimum(dx, S - dx)
        dy = np.abs(y - py)
        dy = np.minimum(dy, S - dy)
        ds.append(np.hypot(dx, dy))
    ds = np.array(ds)
    order = np.argsort(ds, axis=0)
    d1 = np.take_along_axis(ds, order[:1], 0)[0]
    d2 = np.take_along_axis(ds, order[1:2], 0)[0]
    return order[0], d1, d2, pts


def anomalous_crystal():
    cell, d1, d2, pts = voronoi(407, 10)
    rng = np.random.default_rng(402)
    tones = rng.random(len(pts))
    hues = rng.random(len(pts))
    purple = pal("#1f0d36", "#341660", "#4f238c", "#6d36b8", "#9358de", "#b98af0")
    cyanp = pal("#0d2440", "#123f66", "#1b6a92", "#2d9cbf", "#5fd0e6", "#a6f2ff")
    y, x = np.mgrid[0:S, 0:S].astype(float)
    # facet lighting: brighter toward upper-left inside each cell
    light = np.zeros((S, S))
    for i, (px, py) in enumerate(pts):
        m = cell == i
        dx = x - px
        dy = y - py
        dx = (dx + S / 2) % S - S / 2
        dy = (dy + S / 2) % S - S / 2
        light[m] = (0.3 + 0.45 * tones[i] - 0.03 * (dx[m] + dy[m]))
    edge = (d2 - d1) < 0.45
    N = 16
    frames = []
    for f in range(N):
        img = np.zeros((S, S, 4))
        for i in range(len(pts)):
            m = cell == i
            p = cyanp if hues[i] > 0.62 else purple
            img[m] = ramp(light, p, dither=0.5)[m]
        img[edge] = np.where(((x + y) % 3 == 0)[..., None], np.array(hexc("#f0e0ff"), float), np.array(hexc("#b48ae8"), float))[edge]
        # deep inner shadow next to edges on the lower-right side
        sh = np.roll(edge, 1, axis=0) & ~edge
        img[sh] = np.array(hexc("#2a124a"), float) * 0.5 + img[sh] * 0.5
        # moving diagonal shimmer band
        phase = f / N * 48 - 8
        band = (x + y) - phase
        b1 = (np.abs(band) < 0.6)
        b2 = (np.abs(band) >= 0.6) & (np.abs(band) < 1.6)
        img[b1, :3] = np.minimum(255, img[b1, :3] * 1.55 + 40)
        img[b2, :3] = np.minimum(255, img[b2, :3] * 1.2 + 15)
        # twinkle points
        for k, (tx, ty) in enumerate([(3, 4), (11, 9), (7, 13), (13, 2)]):
            if (f + k * 4) % 16 < 2:
                img[ty, tx] = hexc("#ffffff")
                for (a, b) in neighbours(tx, ty):
                    img[b, a, :3] = np.minimum(255, img[b, a, :3] + 70)
        img[..., 3] = 255
        frames.append(img)
    save_strip(frames, "block/anomalous_crystal.png")
    return N


# ---------------------------------------------------------------- singularity residue
def singularity_residue():
    dark = pal("#030207", "#08050f", "#0e0818", "#150c23", "#1e1130", "#29173f")
    y, x = np.mgrid[0:S, 0:S].astype(float)
    w1 = fbm(S, 501, ((2, 0.6), (4, 0.4)))
    w2 = fbm(S, 502, ((2, 0.6), (4, 0.4)))
    # domain warped swirl bands (periodic)
    v = 0.5 + 0.5 * np.sin(2 * np.pi * (x / S + 1.5 * w1) * 2 + 2 * np.pi * (y / S + w2))
    g = white_noise(S, S, 503)
    img = ramp(v * 0.7 + g * 0.3, dark, dither=0.7)
    stars = [(2, 3, "#ffffff", True), (11, 6, "#a6f2ff", False), (6, 12, "#e0b4ff", True),
             (14, 13, "#ffffff", False), (8, 1, "#c8c0ff", False), (4, 8, "#6c5a8a", False),
             (13, 10, "#5a4a78", False)]
    for (sx, sy, c, cross) in stars:
        img[sy, sx] = hexc(c)
        if cross:
            for (a, b) in neighbours(sx, sy):
                img[b, a] = hexc("#3a2c5a")
    save(img, "block/singularity_residue.png")


# ---------------------------------------------------------------- cosmic ash
def cosmic_ash():
    n = fbm(S, 601, ((4, 0.5), (8, 0.5)))
    g = white_noise(S, S, 602)
    img = ramp(n * 0.6 + g * 0.4, pal("#6a6274", "#766e82", "#827a8f", "#8f869c", "#9b93a8", "#a9a1b5"), dither=0.5)
    rng = np.random.default_rng(603)
    for _ in range(8):
        x, y = rng.integers(0, S, 2)
        img[y, x] = hexc("#4f4858")
    for _ in range(6):
        x, y = rng.integers(0, S, 2)
        img[y, x] = hexc("#d9d3df")
    for (x, y) in [(3, 11), (12, 5), (9, 14)]:
        img[y, x] = hexc("#a58fc0")
    save(img, "block/cosmic_ash.png")


def build():
    void_stone()
    ancient_seal_side()
    ancient_seal_bottom()
    ancient_seal_top()
    corrupted_dirt()
    corrupted_dirt_top()
    corrupted_dirt_side()
    anomalous_crystal()
    singularity_residue()
    cosmic_ash()


if __name__ == "__main__":
    build()
