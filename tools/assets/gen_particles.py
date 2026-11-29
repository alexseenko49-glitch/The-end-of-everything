"""Particle sprites: 8x8, 4 frames each (frame 0 = birth, frame 3 = end of life)."""
import numpy as np
from pixlib import *

S = 8


def maps(name, frames, colours):
    for i, rows in enumerate(frames):
        save(charmap(rows, colours), f"particle/{name}_{i}.png")


def void_particle():
    frames = [
        ["........",
         "...vv...",
         "..vVVv..",
         ".vVWVv..",
         "..vVVv..",
         "...vvd..",
         "....dd..",
         "...d...."],
        ["........",
         "........",
         "...vv...",
         "..vVVv..",
         "..vVVd..",
         "...vd...",
         "..dd....",
         "........"],
        ["........",
         "........",
         "........",
         "...vv...",
         "..vVd...",
         "...d....",
         "..d.....",
         "........"],
        ["........",
         "........",
         "........",
         "........",
         "...vd...",
         "..d.....",
         "........",
         "........"],
    ]
    maps("void_particle", frames, {"W": hexc("#e8c4ff"), "V": hexc("#a462e0"), "v": hexc("#6a2fb0", 220),
                                   "d": hexc("#3a1a5c", 170)})


def ring_frames(name, radii, alphas, col_in, col_out):
    for i, (rad, a) in enumerate(zip(radii, alphas)):
        r, th = polar(S)
        img = new(S)
        d = np.abs(r - rad)
        core = d < 0.5
        soft = (d >= 0.5) & (d < 1.1)
        img[core] = (*col_in[:3], 255 * a)
        img[soft] = (*col_out[:3], 255 * a * 0.45)
        save(img, f"particle/{name}_{i}.png")


def gravity_distortion():
    ring_frames("gravity_distortion", [1.6, 2.3, 2.9, 3.5], [0.85, 0.7, 0.5, 0.32],
                hexc("#e4e0ff"), hexc("#8f86d9"))


def white_spark():
    frames = [
        ["...W....",
         "...Y....",
         "...W....",
         "WYWWWYW.",
         "...W....",
         "...Y....",
         "...W....",
         "........"],
        ["........",
         "...Y....",
         ".g.W.g..",
         ".YWWWY..",
         ".g.W.g..",
         "...Y....",
         "........",
         "........"],
        ["........",
         "........",
         "...g....",
         "..gWg...",
         "...g....",
         "........",
         "........",
         "........"],
        ["........",
         "........",
         "...h....",
         "..hYh...",
         "...h....",
         "........",
         "........",
         "........"],
    ]
    maps("white_spark", frames, {"W": hexc("#ffffff"), "Y": hexc("#ffe08a"), "g": hexc("#e0ab3e", 200),
                                 "h": hexc("#b9822a", 110)})


def cosmic_flash():
    frames = [
        ["...w....",
         ".p.W.p..",
         "..wWw...",
         "wWWWWWw.",
         "..wWw...",
         ".p.W.p..",
         "...w....",
         "........"],
        ["........",
         "...w....",
         "..wWw...",
         ".wWWWw..",
         "..wWw...",
         "...w....",
         "........",
         "........"],
        ["........",
         "........",
         "...p....",
         "..pWp...",
         "...p....",
         "........",
         "........",
         "........"],
        ["........",
         "........",
         "...q....",
         "..qwq...",
         "...q....",
         "........",
         "........",
         "........"],
    ]
    maps("cosmic_flash", frames, {"W": hexc("#ffffff"), "w": hexc("#d6ccff", 230), "p": hexc("#8a7ae0", 180),
                                  "q": hexc("#8a7ae0", 90)})


def energy_trail():
    frames = [
        ["........",
         "......cW",
         ".....cCc",
         "....cCc.",
         "...cCc..",
         "..dc....",
         ".d......",
         "........"],
        ["........",
         "........",
         ".....cW.",
         "....cCc.",
         "...dCc..",
         "..d.....",
         "........",
         "........"],
        ["........",
         "........",
         "........",
         "....cC..",
         "...dc...",
         "........",
         "........",
         "........"],
        ["........",
         "........",
         "........",
         "........",
         "...dc...",
         "........",
         "........",
         "........"],
    ]
    maps("energy_trail", frames, {"W": hexc("#ffffff"), "C": hexc("#9ff6ff"), "c": hexc("#3fc6e0", 230),
                                  "d": hexc("#13607a", 170)})


def corruption_spore():
    frames = [
        ["........",
         "........",
         "...hh...",
         "..hVvd..",
         "..hvvd..",
         "...dd...",
         "........",
         "........"],
        ["........",
         "........",
         "........",
         "...hv...",
         "...vd...",
         "........",
         "........",
         "........"],
        ["........",
         "........",
         "........",
         "...v....",
         "...dd...",
         "........",
         "........",
         "........"],
        ["........",
         "........",
         "........",
         "........",
         "...vd...",
         "........",
         "........",
         "........"],
    ]
    maps("corruption_spore", frames, {"h": hexc("#8f45c9"), "V": hexc("#b56cf0"), "v": hexc("#4a226e"),
                                      "d": hexc("#1e0c30", 230)})


IDS = ["void_particle", "gravity_distortion", "white_spark", "cosmic_flash", "energy_trail",
       "corruption_spore"]


def build():
    void_particle()
    gravity_distortion()
    white_spark()
    cosmic_flash()
    energy_trail()
    corruption_spore()


if __name__ == "__main__":
    build()
