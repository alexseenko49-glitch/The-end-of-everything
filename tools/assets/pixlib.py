"""Shared pixel-art helpers for THE END OF EVERYTHING asset generators.

Everything is deterministic: every random source takes an explicit seed.
Images are handled as float numpy arrays (H, W, 4) in 0..255 and saved as RGBA PNGs.
"""
import os
import numpy as np
from PIL import Image

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", ".."))
ASSETS = os.path.join(ROOT, "src", "main", "resources", "assets", "the_end_of_everything")
TEX = os.path.join(ASSETS, "textures")

BAYER4 = np.array([[0, 8, 2, 10],
                   [12, 4, 14, 6],
                   [3, 11, 1, 9],
                   [15, 7, 13, 5]], dtype=float) / 16.0


def hexc(h, a=255):
    h = h.lstrip("#")
    return (int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16), a)


def pal(*hexes):
    return [hexc(h) for h in hexes]


# ---------------------------------------------------------------- palettes
VOID = pal("#06030b", "#0f0719", "#1a0c2a", "#26113d", "#361853", "#4a226e",
           "#622e8e", "#7e3fb2", "#9d58d4", "#bf80ee", "#e0b4ff")
WHITE = pal("#5a3a12", "#8a5a1c", "#b9822a", "#e0ab3e", "#f6cf6a", "#ffe9a6",
            "#fff6d6", "#fffef6")
CYAN = pal("#0c3a4f", "#13607a", "#1f8fa8", "#3fc6e0", "#7ff0ff", "#c8fbff")
ASH = pal("#5b5464", "#6c6476", "#7d7488", "#8f8699", "#a198aa", "#b4acbc",
          "#c7c0cd")


def new(w, h=None):
    h = w if h is None else h
    return np.zeros((h, w, 4), dtype=float)


def save(arr, rel):
    path = os.path.join(TEX, rel)
    os.makedirs(os.path.dirname(path), exist_ok=True)
    a = np.clip(np.round(arr), 0, 255).astype(np.uint8)
    Image.fromarray(a, "RGBA").save(path)
    return path


def save_strip(frames, rel):
    return save(np.concatenate(frames, axis=0), rel)


# ---------------------------------------------------------------- noise
def periodic_noise(size, cells, seed, smooth=True):
    """Tileable value noise of shape (size, size) in 0..1."""
    rng = np.random.default_rng(seed)
    g = rng.random((cells, cells))
    c = np.arange(size) / size * cells
    i0 = np.floor(c).astype(int)
    f = c - i0
    if smooth:
        f = f * f * (3 - 2 * f)
    i1 = (i0 + 1) % cells
    i0 = i0 % cells
    fy = f[:, None]
    fx = f[None, :]
    a = g[np.ix_(i0, i0)]
    b = g[np.ix_(i0, i1)]
    cc = g[np.ix_(i1, i0)]
    d = g[np.ix_(i1, i1)]
    return (a * (1 - fx) + b * fx) * (1 - fy) + (cc * (1 - fx) + d * fx) * fy


def fbm(size, seed, octaves=((2, 0.5), (4, 0.3), (8, 0.2))):
    out = np.zeros((size, size))
    tot = 0
    for k, (cells, w) in enumerate(octaves):
        out += periodic_noise(size, cells, seed * 31 + k) * w
        tot += w
    out /= tot
    out = (out - out.min()) / max(1e-9, out.max() - out.min())
    return out


def white_noise(h, w, seed):
    return np.random.default_rng(seed).random((h, w))


def ramp(values, palette, dither=0.35, offset=(0, 0)):
    """Map 0..1 values onto a palette with ordered (Bayer) dithering."""
    h, w = values.shape
    oy, ox = offset
    b = BAYER4[(np.arange(h)[:, None] + oy) % 4, (np.arange(w)[None, :] + ox) % 4]
    n = len(palette)
    idx = np.floor(np.clip(values, 0, 0.9999) * n + (b - 0.5) * dither)
    idx = np.clip(idx, 0, n - 1).astype(int)
    p = np.array(palette, dtype=float)
    return p[idx]


def put(arr, x, y, col):
    h, w = arr.shape[:2]
    x, y = int(x), int(y)
    if 0 <= x < w and 0 <= y < h:
        arr[y, x] = col


def blend(arr, x, y, col, a):
    h, w = arr.shape[:2]
    x, y = int(x), int(y)
    if 0 <= x < w and 0 <= y < h:
        src = np.array(col[:3], float)
        dst = arr[y, x]
        if dst[3] == 0:
            arr[y, x] = (*src, 255 * a)
        else:
            arr[y, x, :3] = dst[:3] * (1 - a) + src * a
            arr[y, x, 3] = min(255, dst[3] + 255 * a)


def charmap(rows, colors, base=None):
    """Draw an ASCII pixel map. '.' = untouched (transparent on a new image)."""
    h = len(rows)
    w = len(rows[0])
    arr = new(w, h) if base is None else base.copy()
    for y, row in enumerate(rows):
        assert len(row) == w, (y, row, len(row))
        for x, ch in enumerate(row):
            if ch == "." or ch == " ":
                continue
            arr[y, x] = colors[ch]
    return arr


def outline(arr, col, diagonal=False):
    """Add a 1px outline around opaque pixels (into transparent ones)."""
    a = arr[..., 3] > 0
    n = np.zeros_like(a)
    n[1:, :] |= a[:-1, :]
    n[:-1, :] |= a[1:, :]
    n[:, 1:] |= a[:, :-1]
    n[:, :-1] |= a[:, 1:]
    if diagonal:
        n[1:, 1:] |= a[:-1, :-1]
        n[:-1, :-1] |= a[1:, 1:]
        n[1:, :-1] |= a[:-1, 1:]
        n[:-1, 1:] |= a[1:, :-1]
    m = n & ~a
    out = arr.copy()
    out[m] = col
    return out


def polar(size, cx=None, cy=None):
    cx = (size - 1) / 2 if cx is None else cx
    cy = (size - 1) / 2 if cy is None else cy
    y, x = np.mgrid[0:size, 0:size].astype(float)
    dx = x - cx
    dy = y - cy
    return np.hypot(dx, dy), np.arctan2(dy, dx)


def lerp_pal(t, stops):
    """Smooth gradient over [(t, (r,g,b)), ...] -> (..., 3)."""
    t = np.asarray(t, float)
    ts = np.array([s[0] for s in stops])
    cs = np.array([s[1][:3] for s in stops], float)
    out = np.zeros(t.shape + (3,))
    for c in range(3):
        out[..., c] = np.interp(t, ts, cs[:, c])
    return out


def quantize_levels(v, levels, dither=0.5):
    """Posterise a 0..1 field into `levels` steps with Bayer dithering (pixel-stepped falloff)."""
    h, w = v.shape
    b = BAYER4[np.arange(h)[:, None] % 4, np.arange(w)[None, :] % 4]
    q = np.floor(np.clip(v, 0, 1) * (levels - 1) + 0.5 + (b - 0.5) * dither)
    return np.clip(q, 0, levels - 1) / (levels - 1)


def compose_rgba(rgb, alpha):
    out = np.zeros(rgb.shape[:2] + (4,))
    out[..., :3] = np.clip(rgb, 0, 255)
    out[..., 3] = np.clip(alpha, 0, 1) * 255
    out[out[..., 3] < 1] = 0
    return out


def line(arr, x0, y0, x1, y1, col):
    """Bresenham line."""
    x0, y0, x1, y1 = int(round(x0)), int(round(y0)), int(round(x1)), int(round(y1))
    dx = abs(x1 - x0)
    dy = -abs(y1 - y0)
    sx = 1 if x0 < x1 else -1
    sy = 1 if y0 < y1 else -1
    err = dx + dy
    while True:
        put(arr, x0, y0, col)
        if x0 == x1 and y0 == y1:
            break
        e2 = 2 * err
        if e2 >= dy:
            err += dy
            x0 += sx
        if e2 <= dx:
            err += dx
            y0 += sy


def shade(col, f):
    return (min(255, col[0] * f), min(255, col[1] * f), min(255, col[2] * f), col[3])
