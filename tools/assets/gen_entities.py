"""Entity billboard textures (transparent RGBA, radially symmetric, pixel-stepped falloff)."""
import numpy as np
from pixlib import *


def polar_noise(size, seed, terms=14, kmax=9, rscale=0.25):
    """Smooth angular/radial turbulence that is seamless around the circle."""
    rng = np.random.default_rng(seed)
    r, th = polar(size)
    v = np.zeros((size, size))
    for _ in range(terms):
        k = rng.integers(1, kmax + 1)
        kr = rng.normal(0, rscale)
        ph = rng.random() * 2 * np.pi
        a = rng.random()
        v += a * np.sin(k * th + kr * r + ph)
    v = (v - v.min()) / (v.max() - v.min())
    return v


def finish(intensity, colour_stops, levels=8, dither=0.6, alpha_gain=1.0, alpha_curve=1.0):
    q = quantize_levels(intensity, levels, dither)
    rgb = lerp_pal(q, colour_stops)
    a = np.clip(q * alpha_gain, 0, 1) ** alpha_curve
    return compose_rgba(rgb, a)


# ---------------------------------------------------------------- black hole
def bh_core():
    S = 64
    r, th = polar(S)
    R = 24.5
    img = np.zeros((S, S, 4))
    # photon ring with doppler beaming: brighter on one side
    beam = 0.65 + 0.35 * np.cos(th + 0.6)
    ring = np.exp(-((r - R) / 1.2) ** 2) * beam
    glow = np.exp(-np.clip(r - R, 0, None) / 2.6) * (r > R) * 0.55 * beam
    inten = np.clip(np.maximum(ring, glow), 0, 1)
    out = finish(inten, [(0, hexc("#2a0f4a")), (0.35, hexc("#6a2fb0")), (0.7, hexc("#c89cff")),
                         (1, hexc("#fff6ff"))], levels=7)
    disc = r < R - 0.6
    out[disc] = (0, 0, 0, 255)
    # thin dark-violet inner edge so the disc reads as a hole, not a blob
    edge = (r >= R - 1.6) & (r < R - 0.6)
    out[edge] = hexc("#0a0414")
    save(out, "entity/black_hole/core.png")


DISK_STAGES = {
    1: dict(rout=40, arms=2, twist=0.09, turb=0.25, stops=[(0, hexc("#1a0a30")), (0.4, hexc("#3e1d6e")),
                                                           (0.75, hexc("#7a52c0")), (1, hexc("#c4a6f5"))],
            gain=0.75, jets=0, streaks=0),
    2: dict(rout=46, arms=3, twist=0.11, turb=0.35, stops=[(0, hexc("#24083a")), (0.35, hexc("#5e1a8a")),
                                                           (0.7, hexc("#c23fb8")), (1, hexc("#ffb2f0"))],
            gain=0.85, jets=0, streaks=0),
    3: dict(rout=52, arms=3, twist=0.13, turb=0.55, stops=[(0, hexc("#2a0a3a")), (0.3, hexc("#6a1f78")),
                                                           (0.6, hexc("#d4552e")), (0.85, hexc("#ff9a3c")),
                                                           (1, hexc("#ffe0a0"))],
            gain=0.95, jets=0, streaks=0),
    4: dict(rout=58, arms=4, twist=0.15, turb=0.6, stops=[(0, hexc("#3a0808")), (0.3, hexc("#8a1414")),
                                                          (0.55, hexc("#e0401c")), (0.8, hexc("#ff9a2a")),
                                                          (1, hexc("#fff0b0"))],
            gain=1.0, jets=2, streaks=0),
    5: dict(rout=63, arms=5, twist=0.17, turb=0.7, stops=[(0, hexc("#3a1460")), (0.3, hexc("#8a4ad8")),
                                                          (0.6, hexc("#d6b4ff")), (0.85, hexc("#f6eaff")),
                                                          (1, hexc("#ffffff"))],
            gain=1.0, jets=2, streaks=18),
}


def accretion_disk(stage):
    S = 128
    p = DISK_STAGES[stage]
    r, th = polar(S)
    rin = 22.0
    rout = p["rout"]
    t = np.clip((r - rin) / (rout - rin), 0, 1)
    # radial profile: hot inner edge, soft outer falloff
    prof = np.where(r < rin, 0, (1 - t) ** 1.1 * (0.7 + 0.3 * np.exp(-t * 5)))
    prof *= np.clip((r - rin) / 2.0, 0, 1)
    # logarithmic spiral arms
    arms = 0.5 + 0.5 * np.cos(p["arms"] * (th - p["twist"] * 9 * np.log(np.maximum(r, 1) / rin)) + stage)
    arms = arms ** 1.3
    turb = polar_noise(S, 800 + stage, kmax=6 + stage * 2, rscale=0.15 + 0.05 * stage)
    fine = polar_noise(S, 900 + stage, terms=20, kmax=24, rscale=0.6)
    mix = arms * (1 - p["turb"] * 0.6) + turb * p["turb"] * 0.6
    inten = prof * (0.2 + 1.1 * mix) * (0.8 + 0.4 * fine)
    if p["jets"]:
        for k in range(p["jets"]):
            a = np.pi * k + 0.4
            d = np.abs(np.angle(np.exp(1j * (th - a))))
            jet = np.exp(-(d * r / 3.6) ** 2) * np.clip(1 - (r - rin) / 44, 0, 1) ** 0.7 * (r > rin)
            inten = np.maximum(inten, jet * 0.95)
    if p["streaks"]:
        rng = np.random.default_rng(1000 + stage)
        for _ in range(p["streaks"]):
            a = rng.random() * 2 * np.pi
            ln = rng.uniform(0.5, 1.0) * (63 - rin)
            d = np.abs(np.angle(np.exp(1j * (th - a - 0.004 * (r - rin)))))
            st = np.exp(-(d * r / 0.9) ** 2) * np.clip(1 - (r - rin) / ln, 0, 1) * (r > rin)
            inten = np.maximum(inten, st * rng.uniform(0.6, 1.0))
    inten = np.clip(inten * p["gain"] * 1.5, 0, 1)
    out = finish(inten, p["stops"], levels=8, alpha_curve=0.8)
    out[r < rin - 0.5] = 0
    save(out, f"entity/black_hole/accretion_disk_{stage}.png")


def lensing_halo():
    S = 128
    r, th = polar(S)
    band = np.exp(-((r - 46) / 9) ** 2)
    rings = 0.6 + 0.4 * np.cos(r * 0.9)
    arcs = 0.75 + 0.25 * np.cos(2 * th + 0.3)
    inten = np.clip(band * rings * arcs, 0, 1)
    q = quantize_levels(inten, 6, 0.7)
    rgb = lerp_pal(q, [(0, hexc("#3a3a9a")), (0.6, hexc("#7a7af0")), (1, hexc("#cfc6ff"))])
    out = compose_rgba(rgb, q * 0.38)
    save(out, "entity/black_hole/lensing_halo.png")


def small_black_hole():
    S = 32
    r, th = polar(S)
    R = 8.2
    rng = np.random.default_rng(1100)
    # crackling rim: jagged radial spikes
    spikes = np.zeros((S, S))
    for _ in range(9):
        a = rng.random() * 2 * np.pi
        ln = rng.uniform(3, 7)
        jit = rng.random() * 2 * np.pi
        d = np.abs(np.angle(np.exp(1j * (th - a - 0.12 * np.sin(r * 1.7 + jit)))))
        sp = np.exp(-(d * r / 0.7) ** 2) * np.clip(1 - (r - R) / ln, 0, 1) * (r > R - 0.5)
        spikes = np.maximum(spikes, sp)
    rim = np.exp(-((r - R) / 1.0) ** 2) * (0.75 + 0.25 * np.sin(th * 7))
    glow = np.exp(-np.clip(r - R, 0, None) / 2.4) * (r > R) * 0.5
    inten = np.clip(np.maximum.reduce([rim, glow, spikes]), 0, 1)
    out = finish(inten, [(0, hexc("#24083a")), (0.4, hexc("#6a2fb0")), (0.75, hexc("#c58af2")),
                         (1, hexc("#ffffff"))], levels=6)
    out[r < R - 0.6] = (0, 0, 0, 255)
    out[(r >= R - 1.5) & (r < R - 0.6)] = hexc("#120620")
    save(out, "entity/small_black_hole.png")


# ---------------------------------------------------------------- white hole
def wh_core():
    S = 64
    r, th = polar(S)
    R = 19.5
    inner = np.clip(1 - r / R, 0, 1)
    sphere_q = quantize_levels(1 - (1 - inner) ** 1.6, 7, 0.6)
    rgb = lerp_pal(sphere_q, [(0, hexc("#f2b744")), (0.3, hexc("#ffd977")), (0.6, hexc("#fff3c4")),
                              (1, hexc("#ffffff"))])
    out = compose_rgba(rgb, np.ones_like(r))
    flick = 0.8 + 0.2 * np.cos(th * 9) * np.cos(th * 4 + 1)
    cor = np.exp(-np.clip(r - R, 0, None) / 4.0) * flick * (r >= R)
    cq = quantize_levels(np.clip(cor, 0, 1), 7, 0.7)
    crgb = lerp_pal(cq, [(0, hexc("#b9822a")), (0.5, hexc("#f6c24a")), (1, hexc("#fff0b8"))])
    corona = compose_rgba(crgb, cq)
    out = np.where((r < R)[..., None], out, corona)
    # rim highlight
    out[(r >= R - 1.2) & (r < R)] = hexc("#ffe08a")
    save(out, "entity/white_hole/core.png")


def corona(stage):
    S = 128
    r, th = polar(S)
    rng = np.random.default_rng(1200 + stage)
    reach = [0, 30, 38, 46, 53, 59, 63][stage]
    nrays = [0, 8, 12, 16, 22, 28, 36][stage]
    soft = np.exp(-(r / (reach * 0.45)) ** 2)
    rays = np.zeros((S, S))
    hue = np.zeros((S, S))
    for i in range(nrays):
        a = i / nrays * 2 * np.pi + rng.normal(0, 0.06)
        ln = reach * (rng.uniform(0.55, 1.0) if i % 2 else 1.0)
        w = rng.uniform(1.0, 2.2) * (1 + stage * 0.1)
        d = np.abs(np.angle(np.exp(1j * (th - a))))
        ray = np.exp(-(d * r / w) ** 2) * np.clip(1 - r / ln, 0, 1) ** 0.9
        sel = ray > rays
        rays = np.maximum(rays, ray)
        hue[sel] = i % 3
    inten = np.clip(np.maximum(soft * 0.8, rays), 0, 1)
    q = quantize_levels(inten, 8, 0.6)
    white_gold = lerp_pal(q, [(0, hexc("#9a6a1e")), (0.4, hexc("#f2b744")), (0.75, hexc("#fff0b8")),
                              (1, hexc("#ffffff"))])
    rgb = white_gold
    if stage >= 4:
        cyan = lerp_pal(q, [(0, hexc("#0f5a78")), (0.4, hexc("#3fc6e0")), (0.75, hexc("#c8fbff")),
                            (1, hexc("#ffffff"))])
        mag = lerp_pal(q, [(0, hexc("#7a2a6a")), (0.4, hexc("#e07ad0")), (0.75, hexc("#ffd6f6")),
                           (1, hexc("#ffffff"))])
        prism = np.where((hue == 1)[..., None], cyan, white_gold)
        if stage == 6:
            prism = np.where((hue == 2)[..., None], mag, prism)
        far = (r > reach * 0.25)[..., None]
        rgb = np.where(far, prism, white_gold)
    out = compose_rgba(rgb, q * (0.75 + 0.05 * stage))
    save(out, f"entity/white_hole/corona_{stage}.png")


# ---------------------------------------------------------------- misc
def energy_projectile():
    S = 32
    y, x = np.mgrid[0:S, 0:S].astype(float)
    cx, cy = 20.5, 15.5
    r = np.hypot(x - cx, y - cy)
    orb = np.clip(1 - r / 5.5, 0, 1)
    # tail toward -X, tapering
    dx = cx - x
    taper = np.clip(1 - dx / 18, 0, 1)
    tail = (dx > 0) * np.exp(-((y - cy) / (0.5 + 3.4 * taper)) ** 2) * taper ** 0.9
    wob = 0.85 + 0.15 * np.sin(dx * 1.3)
    glow = np.exp(-r / 4.0) * 0.8
    inten = np.clip(np.maximum.reduce([orb * 1.6, tail * wob * 1.25, glow]), 0, 1)
    out = finish(inten, [(0, hexc("#0c3a4f")), (0.35, hexc("#1f8fa8")), (0.65, hexc("#7ff0ff")),
                         (0.85, hexc("#c8fbff")), (1, hexc("#ffffff"))], levels=7)
    save(out, "entity/energy_projectile.png")


def collision_flash():
    S = 128
    r, th = polar(S)
    core = np.exp(-(r / 14) ** 2)
    rng = np.random.default_rng(1300)
    rays = np.zeros((S, S))
    for i in range(4):
        a = i * np.pi / 2
        d = np.abs(np.angle(np.exp(1j * (th - a))))
        rays = np.maximum(rays, np.exp(-(d * r / 1.6) ** 2) * np.clip(1 - r / 64, 0, 1) ** 0.6)
    for i in range(4):
        a = i * np.pi / 2 + np.pi / 4
        d = np.abs(np.angle(np.exp(1j * (th - a))))
        rays = np.maximum(rays, 0.85 * np.exp(-(d * r / 1.2) ** 2) * np.clip(1 - r / 46, 0, 1) ** 0.8)
    for i in range(24):
        a = rng.random() * 2 * np.pi
        ln = rng.uniform(18, 50)
        d = np.abs(np.angle(np.exp(1j * (th - a))))
        rays = np.maximum(rays, rng.uniform(0.4, 0.7) * np.exp(-(d * r / 0.8) ** 2) * np.clip(1 - r / ln, 0, 1))
    halo = np.exp(-(r / 34) ** 2) * 0.45
    inten = np.clip(np.maximum.reduce([core * 1.3, rays, halo]), 0, 1)
    q = quantize_levels(inten, 9, 0.6)
    rgb = lerp_pal(q, [(0, hexc("#7a7ad0")), (0.3, hexc("#c6c0ff")), (0.6, hexc("#fff3d6")),
                       (1, hexc("#ffffff"))])
    out = compose_rgba(rgb, q ** 0.8)
    save(out, "entity/collision_flash.png")


def build():
    bh_core()
    for s in range(1, 6):
        accretion_disk(s)
    lensing_halo()
    small_black_hole()
    wh_core()
    for s in range(1, 7):
        corona(s)
    energy_projectile()
    collision_flash()


if __name__ == "__main__":
    build()
