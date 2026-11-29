"""Blockstates, block/item models, 1.21.4+ item definitions, particle definitions and .mcmeta files."""
import json
import os
from PIL import Image
from pixlib import ASSETS, TEX

NS = "the_end_of_everything"


def write(rel, obj):
    p = os.path.join(ASSETS, rel)
    os.makedirs(os.path.dirname(p), exist_ok=True)
    with open(p, "w") as f:
        json.dump(obj, f, indent=2)
        f.write("\n")


BLOCKS = {
    "ancient_seal": ("minecraft:block/cube_bottom_top",
                     {"top": "ancient_seal_top", "side": "ancient_seal_side", "bottom": "ancient_seal_bottom"}),
    "void_stone": ("minecraft:block/cube_all", {"all": "void_stone"}),
    "corrupted_dirt": ("minecraft:block/cube_bottom_top",
                       {"top": "corrupted_dirt_top", "side": "corrupted_dirt_side", "bottom": "corrupted_dirt"}),
    "anomalous_crystal": ("minecraft:block/cube_all", {"all": "anomalous_crystal"}),
    "singularity_residue": ("minecraft:block/cube_all", {"all": "singularity_residue"}),
    "cosmic_ash": ("minecraft:block/cube_all", {"all": "cosmic_ash"}),
}

ITEMS = ["white_hole_shard", "white_hole_core", "void_essence", "anomaly_detector", "anomaly_journal"]

# Display transforms copied verbatim from the vanilla 1.21.11 client jar (assets/minecraft/models/item/bow.json)
BOW_DISPLAY = {
    "thirdperson_righthand": {"rotation": [-80, 260, -40], "translation": [-1, -2, 2.5], "scale": [0.9, 0.9, 0.9]},
    "thirdperson_lefthand": {"rotation": [-80, -280, 40], "translation": [-1, -2, 2.5], "scale": [0.9, 0.9, 0.9]},
    "firstperson_righthand": {"rotation": [0, -90, 25], "translation": [1.13, 3.2, 1.13], "scale": [0.68, 0.68, 0.68]},
    "firstperson_lefthand": {"rotation": [0, 90, -25], "translation": [1.13, 3.2, 1.13], "scale": [0.68, 0.68, 0.68]},
}

PARTICLES = ["void_particle", "gravity_distortion", "white_spark", "cosmic_flash", "energy_trail",
             "corruption_spore"]

# animated textures: path -> animation block (frame count is derived from the image height)
ANIMATIONS = {
    "block/ancient_seal_top.png": {"frametime": 4, "interpolate": True},
    "block/anomalous_crystal.png": {"frametime": 3},
    "item/white_hole_shard.png": None,  # built below (hold first frame, then glint)
}


def model(id_):
    return {"type": "minecraft:model", "model": f"{NS}:{id_}"}


def build():
    for b, (parent, tex) in BLOCKS.items():
        write(f"blockstates/{b}.json", {"variants": {"": {"model": f"{NS}:block/{b}"}}})
        write(f"models/block/{b}.json", {"parent": parent,
                                         "textures": {k: f"{NS}:block/{v}" for k, v in tex.items()}})
        write(f"items/{b}.json", {"model": model(f"block/{b}")})
    for it in ITEMS:
        write(f"models/item/{it}.json", {"parent": "minecraft:item/generated",
                                         "textures": {"layer0": f"{NS}:item/{it}"}})
        write(f"items/{it}.json", {"model": model(f"item/{it}")})
    # bow (mirrors vanilla 1.21.11 items/bow.json exactly, with our model ids)
    for suffix in ["", "_pulling_0", "_pulling_1", "_pulling_2"]:
        write(f"models/item/white_hole_bow{suffix}.json", {
            "parent": "minecraft:item/bow",
            "textures": {"layer0": f"{NS}:item/white_hole_bow{suffix}"},
            "display": BOW_DISPLAY,
        })
    write("items/white_hole_bow.json", {"model": {
        "type": "minecraft:condition",
        "on_false": model("item/white_hole_bow"),
        "on_true": {
            "type": "minecraft:range_dispatch",
            "entries": [
                {"model": model("item/white_hole_bow_pulling_1"), "threshold": 0.65},
                {"model": model("item/white_hole_bow_pulling_2"), "threshold": 0.9},
            ],
            "fallback": model("item/white_hole_bow_pulling_0"),
            "property": "minecraft:use_duration",
            "scale": 0.05,
        },
        "property": "minecraft:using_item",
    }})
    for p in PARTICLES:
        write(f"particles/{p}.json", {"textures": [f"{NS}:{p}_{i}" for i in range(4)]})
    # mcmeta
    for rel, anim in ANIMATIONS.items():
        im = Image.open(os.path.join(TEX, rel))
        n = im.height // im.width
        if anim is None:
            anim = {"frametime": 2, "frames": [{"index": 0, "time": 40}] + list(range(1, n))}
        p = os.path.join(TEX, rel + ".mcmeta")
        with open(p, "w") as f:
            json.dump({"animation": anim}, f, indent=2)
            f.write("\n")


if __name__ == "__main__":
    build()
