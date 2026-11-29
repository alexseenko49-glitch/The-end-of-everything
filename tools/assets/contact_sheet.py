"""Render contact sheets of every texture (nearest-neighbour upscaled) for visual review.

usage: python3 contact_sheet.py OUT_DIR [subdir ...]
Animated strips are shown as their first frame plus a few later frames.
Blocks are also shown as a 3x3 tiled patch to check seams.
"""
import os
import sys
from PIL import Image, ImageDraw
from pixlib import TEX

BG1, BG2 = (60, 60, 66, 255), (90, 90, 98, 255)


def checker(w, h, s=8):
    im = Image.new("RGBA", (w, h), BG1)
    d = ImageDraw.Draw(im)
    for y in range(0, h, s):
        for x in range(0, w, s):
            if (x // s + y // s) % 2:
                d.rectangle([x, y, x + s - 1, y + s - 1], fill=BG2)
    return im


def tiles_for(path, rel):
    im = Image.open(path).convert("RGBA")
    w, h = im.size
    out = []
    if h > w and h % w == 0:
        n = h // w
        picks = sorted(set([0, n // 4, n // 2, 3 * n // 4]))
        for i in picks:
            out.append((f"{rel}[{i}/{n}]", im.crop((0, i * w, w, i * w + w))))
    else:
        out.append((rel, im))
    if rel.startswith("block/"):
        f = out[0][1]
        t = Image.new("RGBA", (f.width * 3, f.height * 3))
        for yy in range(3):
            for xx in range(3):
                t.paste(f, (xx * f.width, yy * f.height))
        out.append((rel + " tiled", t))
    return out


def sheet(items, out, cell=160, cols=6):
    rows = (len(items) + cols - 1) // cols
    W, H = cols * cell, rows * (cell + 14)
    S = Image.new("RGBA", (W, H), (25, 25, 30, 255))
    d = ImageDraw.Draw(S)
    for i, (name, im) in enumerate(items):
        cx, cy = (i % cols) * cell, (i // cols) * (cell + 14)
        sc = max(1, min((cell - 8) // im.width, (cell - 8) // im.height))
        big = im.resize((im.width * sc, im.height * sc), Image.NEAREST)
        bg = checker(big.width, big.height)
        bg.alpha_composite(big)
        S.paste(bg, (cx + (cell - big.width) // 2, cy + (cell - big.height) // 2))
        d.text((cx + 2, cy + cell), name[-26:], fill=(230, 230, 230, 255))
    S.save(out)


def main():
    out = sys.argv[1]
    subs = sys.argv[2:] or ["block", "item", "particle", "entity", "gui"]
    os.makedirs(out, exist_ok=True)
    for sub in subs:
        items = []
        base = os.path.join(TEX, sub)
        for dp, _, fs in sorted(os.walk(base)):
            for f in sorted(fs):
                if f.endswith(".png"):
                    p = os.path.join(dp, f)
                    items += tiles_for(p, os.path.relpath(p, TEX))
        if items:
            cell = 160 if sub in ("block", "item", "particle") else 280
            sheet(items, os.path.join(out, f"sheet_{sub}.png"), cell=cell, cols=6 if cell == 160 else 4)
            print("sheet", sub, len(items))


if __name__ == "__main__":
    main()
