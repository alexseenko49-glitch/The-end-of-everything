"""Mod icon: a black hole devouring a floating pixel-art Minecraft island, with a white-hole spark.
Drawn at 64x64 and upscaled 2x (nearest) to 128x128 so it keeps a crisp pixel-art look."""
import os
import numpy as np
from PIL import Image
from pixlib import *

S = 64


def build():
    y, x = np.mgrid[0:S, 0:S].astype(float)
    # ---- space background
    bgv = np.clip((y / S) * 0.6 + fbm(S, 3001, ((4, 0.6), (8, 0.4))) * 0.5, 0, 1)
    img = ramp(bgv, pal("#05020a", "#0a0514", "#100820", "#170c2b", "#1f1036"), dither=0.8)
    rng = np.random.default_rng(3002)
    for _ in range(40):
        sx, sy = rng.integers(0, S, 2)
        img[sy, sx] = hexc(rng.choice(["#6a5a8a", "#9a8ab8", "#ffffff", "#7ff0ff"], p=[0.5, 0.3, 0.12, 0.08]))
    # ---- black hole with tilted accretion disk
    cx, cy = 40.5, 21.5
    dx, dy = x - cx, y - cy
    th = np.arctan2(dy / 0.38, dx)
    re = np.hypot(dx, dy / 0.38)              # elliptical radius (disk plane)
    rr = np.hypot(dx, dy)
    R = 7.2
    arms = 0.5 + 0.5 * np.cos(3 * (th - 0.8 * np.log(np.maximum(re, 1) / 9)))
    prof = np.clip(1 - (re - 9) / 14, 0, 1) * (re > 9)
    inten = np.clip(prof * (0.45 + 0.75 * arms), 0, 1)
    q = quantize_levels(inten, 7, 0.6)
    disk_rgb = lerp_pal(q, [(0, hexc("#2a0a3a")), (0.3, hexc("#7a1f8a")), (0.55, hexc("#d4552e")),
                            (0.8, hexc("#ffb060")), (1, hexc("#fff3d6"))])
    # back half of the disk (above the hole) bent over the top by lensing
    back = (dy < 0) & (q > 0)
    img[back, :3] = disk_rgb[back]
    # lensed arc over the top of the hole
    arc = (rr > R) & (rr < R + 2.2) & (dy < 1)
    aq = quantize_levels(np.clip(1 - (rr - R) / 2.2, 0, 1), 4, 0.5)
    img[arc, :3] = lerp_pal(aq[arc], [(0, hexc("#7a1f8a")), (1, hexc("#ffd9a0"))])
    # photon ring + hole
    ring = (rr >= R - 0.7) & (rr < R + 0.6)
    img[ring] = hexc("#e8c4ff")
    img[rr < R - 0.7] = hexc("#000000")
    # front half of the disk crosses in front of the hole
    front = (dy >= 0) & (q > 0)
    img[front, :3] = disk_rgb[front]
    # glow halo
    halo = (rr > R + 2) & (rr < R + 6) & (q == 0)
    img[halo, :3] = img[halo, :3] * 0.6 + np.array([90, 40, 140]) * 0.4

    # ---- floating island (side view)
    grass = pal("#3f7a2a", "#4f8f33", "#5fa63c", "#77bd4c")
    dirt = pal("#5a3c26", "#6b4a30", "#7c573a", "#8f6847")
    stone = pal("#4a4a52", "#5c5c64", "#6e6e76", "#808088")
    n = white_noise(S, S, 3003)
    top = 41
    left, right = 2, 30
    for xx in range(left, right + 1):
        # crumbling right side: column depth shrinks
        depth_bottom = 60 - int(abs(xx - 14) * 0.55) - (2 if xx % 3 == 0 else 0)
        col_top = top + (1 if xx in (3, 29) else 0) + (1 if xx == 30 else 0)
        for yy in range(col_top, depth_bottom):
            d = yy - col_top
            if d < 2:
                c = grass[int(n[yy, xx] * 3.99)]
                if d == 0 and n[yy, xx] > 0.7:
                    c = grass[3]
            elif d < 3 and n[yy, xx] > 0.5:
                c = grass[0]
            elif d < 9:
                c = dirt[int(n[yy, xx] * 3.99)]
            else:
                c = stone[int(n[yy, xx] * 3.99)]
                if n[yy, xx] > 0.93:
                    c = hexc("#3a8fa0")  # a little diamond ore, for flavour
            img[yy, xx] = c
    # block grid hints (dark seams every 4px like tiny blocks)
    for xx in range(left, right + 1):
        for yy in range(top, 61):
            if img[yy, xx][3] and (xx % 5 == 0) and yy > top + 2 and img[yy, xx][0] < 0x90 and n[yy, xx] < 0.25:
                img[yy, xx, :3] *= 0.8
    # tree
    for yy in range(34, 41):
        img[yy, 9] = hexc("#5a3c1e")
        img[yy, 10] = hexc("#6e4a26")
    leaves = pal("#2e5e1e", "#3c7526", "#4f8f33")
    for yy in range(27, 36):
        for xx in range(5, 15):
            if (xx - 9.5) ** 2 / 20 + (yy - 31.5) ** 2 / 14 < 1:
                img[yy, xx] = leaves[int(n[yy, xx] * 2.99)]
    # tilted (corrupted) grass near the tear
    for xx in range(24, 31):
        if img[top, xx][3]:
            img[top, xx] = hexc("#6b6177") if xx > 26 else hexc("#5c5366")
    # outline the island
    isl = np.zeros_like(img)
    isl_mask = (x >= left - 1) & (x <= right + 1) & (y >= 26) & (y <= 61)
    isl[isl_mask] = img[isl_mask]
    # ---- debris blocks spiralling into the hole
    debris = [(33, 40, 3, "g"), (36, 34, 3, "d"), (38, 30, 2, "g"), (31, 33, 2, "s"), (34, 28, 2, "d"),
              (28, 30, 2, "g"), (31, 25, 1, "s"), (35, 25, 1, "d")]
    for (bx, by, sz, kind) in debris:
        for j in range(sz):
            for i in range(sz):
                if kind == "g":
                    c = grass[2] if j == 0 else dirt[2 - (i % 2)]
                elif kind == "d":
                    c = dirt[1 + (i + j) % 2]
                else:
                    c = stone[1 + (i + j) % 2]
                img[by + j, bx + i] = c
        # violet motion streak trailing behind (away from hole)
        vx, vy = cx - bx, cy - by
        L = np.hypot(vx, vy)
        for t in range(1, 3 + sz):
            px, py = int(round(bx - vx / L * t)), int(round(by + sz - 1 - vy / L * t))
            if 0 <= px < S and 0 <= py < S and img[py, px][0] < 0x60:
                img[py, px] = hexc("#7e3fb2") if t < 3 else hexc("#4a226e")
    # ---- white hole spark (bottom right)
    wx, wy = 54, 51
    spark = [(0, 0, "#ffffff"), (1, 0, "#fff3c4"), (-1, 0, "#fff3c4"), (0, 1, "#fff3c4"), (0, -1, "#fff3c4"),
             (2, 0, "#f6cf6a"), (-2, 0, "#f6cf6a"), (0, 2, "#f6cf6a"), (0, -2, "#f6cf6a"),
             (3, 0, "#b9822a"), (-3, 0, "#b9822a"), (0, 3, "#7ff0ff"), (0, -3, "#7ff0ff"),
             (4, 0, "#5a3a12"), (-4, 0, "#5a3a12"), (0, 4, "#3fc6e0"), (0, -4, "#3fc6e0"),
             (1, 1, "#ffe08a"), (-1, -1, "#ffe08a"), (1, -1, "#ffe08a"), (-1, 1, "#ffe08a"),
             (2, 2, "#3fc6e0"), (-2, -2, "#3fc6e0"), (2, -2, "#b9822a"), (-2, 2, "#b9822a")]
    for (ax, ay, c) in spark:
        img[wy + ay, wx + ax] = hexc(c)
    # ---- frame vignette: darken the outermost ring of pixels
    img[0, :, :3] *= 0.6
    img[-1, :, :3] *= 0.6
    img[:, 0, :3] *= 0.6
    img[:, -1, :3] *= 0.6
    img[..., 3] = 255
    a = np.clip(np.round(img), 0, 255).astype(np.uint8)
    im = Image.fromarray(a, "RGBA").resize((128, 128), Image.NEAREST)
    im.save(os.path.join(ASSETS, "icon.png"))


if __name__ == "__main__":
    build()
