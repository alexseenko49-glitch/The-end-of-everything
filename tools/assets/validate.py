"""Validate every client asset of THE END OF EVERYTHING against the asset contract.
Exit code 0 = all good. Run: python3 tools/assets/validate.py"""
import glob
import json
import os
import sys
from PIL import Image
from pixlib import ASSETS, TEX

NS = "the_end_of_everything"
errors = []
checks = 0


def err(msg):
    errors.append(msg)


def ok():
    global checks
    checks += 1


BLOCKS = ["ancient_seal", "void_stone", "corrupted_dirt", "anomalous_crystal", "singularity_residue", "cosmic_ash"]
ITEMS = ["white_hole_shard", "white_hole_core", "void_essence", "anomaly_detector", "anomaly_journal",
         "white_hole_bow"]
PARTICLES = ["void_particle", "gravity_distortion", "white_spark", "cosmic_flash", "energy_trail",
             "corruption_spore"]
SOUND_KEYS = ["black_hole.hum", "black_hole.roar", "black_hole.consume", "black_hole.hit", "black_hole.spawn",
              "small_black_hole.ambient", "small_black_hole.hurt", "small_black_hole.death",
              "white_hole.ambient", "white_hole.tame", "white_hole.evolve", "white_hole.eject", "seal.break",
              "anomaly.whisper", "anomaly.rumble", "countdown.pulse", "bow.charge", "bow.shoot",
              "cosmic_rebirth", "cosmic_event"]

# expected (width, frame height) per texture; animated strips are W x (H*n)
SIZES = {
    "block/ancient_seal_top.png": (16, 16), "block/ancient_seal_side.png": (16, 16),
    "block/ancient_seal_bottom.png": (16, 16), "block/void_stone.png": (16, 16),
    "block/corrupted_dirt.png": (16, 16), "block/corrupted_dirt_top.png": (16, 16),
    "block/corrupted_dirt_side.png": (16, 16), "block/anomalous_crystal.png": (16, 16),
    "block/singularity_residue.png": (16, 16), "block/cosmic_ash.png": (16, 16),
    "item/white_hole_shard.png": (16, 16), "item/white_hole_core.png": (16, 16),
    "item/void_essence.png": (16, 16), "item/anomaly_detector.png": (16, 16),
    "item/anomaly_journal.png": (16, 16), "item/white_hole_bow.png": (16, 16),
    "item/white_hole_bow_pulling_0.png": (16, 16), "item/white_hole_bow_pulling_1.png": (16, 16),
    "item/white_hole_bow_pulling_2.png": (16, 16),
    "entity/black_hole/core.png": (64, 64), "entity/black_hole/lensing_halo.png": (128, 128),
    "entity/small_black_hole.png": (32, 32), "entity/white_hole/core.png": (64, 64),
    "entity/energy_projectile.png": (32, 32), "entity/collision_flash.png": (128, 128),
    "gui/journal.png": (256, 256), "gui/bow_charge_bar.png": (128, 16), "gui/stage_icons.png": (96, 16),
    "gui/detector_overlay.png": (64, 64),
}
for i in range(1, 6):
    SIZES[f"entity/black_hole/accretion_disk_{i}.png"] = (128, 128)
for i in range(1, 7):
    SIZES[f"entity/white_hole/corona_{i}.png"] = (128, 128)
for p in PARTICLES:
    for i in range(4):
        SIZES[f"particle/{p}_{i}.png"] = (8, 8)
ANIMATED = {"block/ancient_seal_top.png", "block/anomalous_crystal.png", "item/white_hole_shard.png"}


def load(path):
    try:
        with open(path) as f:
            return json.load(f)
    except Exception as e:  # noqa
        err(f"JSON parse error {path}: {e}")
        return None


def split(rid):
    if ":" in rid:
        ns, p = rid.split(":", 1)
    else:
        ns, p = "minecraft", rid
    return ns, p


def tex_exists(rid):
    ns, p = split(rid)
    if ns != NS:
        return True  # vanilla
    return os.path.isfile(os.path.join(TEX, p + ".png"))


def model_exists(rid):
    ns, p = split(rid)
    if ns != NS:
        return True
    return os.path.isfile(os.path.join(ASSETS, "models", p + ".json"))


def walk_item_models(node, out):
    if isinstance(node, dict):
        if node.get("type") in ("minecraft:model", "model") and "model" in node:
            out.append(node["model"])
        for v in node.values():
            walk_item_models(v, out)
    elif isinstance(node, list):
        for v in node:
            walk_item_models(v, out)


def main():
    # 1. every JSON / mcmeta parses
    for p in glob.glob(os.path.join(ASSETS, "**", "*.json"), recursive=True) + \
            glob.glob(os.path.join(ASSETS, "**", "*.mcmeta"), recursive=True):
        if load(p) is not None:
            ok()
    # 2. models reference existing textures and parents
    for p in glob.glob(os.path.join(ASSETS, "models", "**", "*.json"), recursive=True):
        m = load(p) or {}
        for k, v in m.get("textures", {}).items():
            if not v.startswith("#"):
                (ok() if tex_exists(v) else err(f"{p}: missing texture {v}"))
        if "parent" in m:
            (ok() if model_exists(m["parent"]) else err(f"{p}: missing parent {m['parent']}"))
    # 3. blocks: blockstate + model + item definition
    for b in BLOCKS:
        bs = load(os.path.join(ASSETS, "blockstates", f"{b}.json"))
        if not bs:
            err(f"block {b}: missing blockstate")
            continue
        for var in bs.get("variants", {}).values():
            (ok() if model_exists(var["model"]) else err(f"blockstate {b}: missing model {var['model']}"))
        if "" not in bs.get("variants", {}):
            err(f"blockstate {b}: no \"\" variant")
        (ok() if os.path.isfile(os.path.join(ASSETS, "models/block", f"{b}.json")) else err(f"block {b}: no model"))
        it = load(os.path.join(ASSETS, "items", f"{b}.json"))
        if not it:
            err(f"block {b}: missing items/ definition")
        else:
            refs = []
            walk_item_models(it, refs)
            for r in refs:
                (ok() if model_exists(r) else err(f"items/{b}.json: missing model {r}"))
    # 4. items: item definition + model
    for i in ITEMS:
        it = load(os.path.join(ASSETS, "items", f"{i}.json"))
        if not it:
            err(f"item {i}: missing items/ definition")
            continue
        refs = []
        walk_item_models(it, refs)
        if not refs:
            err(f"items/{i}.json references no model")
        for r in refs:
            (ok() if model_exists(r) else err(f"items/{i}.json: missing model {r}"))
    bow = load(os.path.join(ASSETS, "items", "white_hole_bow.json")) or {}
    m = bow.get("model", {})
    if not (m.get("type") == "minecraft:condition" and m.get("property") == "minecraft:using_item"
            and m.get("on_true", {}).get("type") == "minecraft:range_dispatch"
            and m["on_true"].get("property") == "minecraft:use_duration" and m["on_true"].get("scale") == 0.05
            and [e["threshold"] for e in m["on_true"].get("entries", [])] == [0.65, 0.9]):
        err("items/white_hole_bow.json does not mirror vanilla bow structure")
    else:
        ok()
    # 5. particles
    for pid in PARTICLES:
        pj = load(os.path.join(ASSETS, "particles", f"{pid}.json"))
        if not pj:
            err(f"particle {pid}: missing json")
            continue
        for t in pj.get("textures", []):
            ns, p = split(t)
            (ok() if os.path.isfile(os.path.join(TEX, "particle", p + ".png")) else err(f"particle {pid}: missing {t}"))
    # 6. textures: RGBA, sizes, animations
    for rel, (w, h) in SIZES.items():
        p = os.path.join(TEX, rel)
        if not os.path.isfile(p):
            err(f"missing texture {rel}")
            continue
        im = Image.open(p)
        if im.mode != "RGBA":
            err(f"{rel}: mode {im.mode}, expected RGBA")
        if rel in ANIMATED:
            if im.width != w or im.height % w != 0 or im.height // w < 2:
                err(f"{rel}: animated strip must be {w}x(n*{w}), got {im.size}")
            mm = load(p + ".mcmeta")
            if not mm or "animation" not in mm:
                err(f"{rel}: missing/invalid .mcmeta")
            else:
                n = im.height // w
                for fr in mm["animation"].get("frames", []):
                    idx = fr["index"] if isinstance(fr, dict) else fr
                    if idx >= n:
                        err(f"{rel}.mcmeta: frame {idx} out of range ({n})")
        elif im.size != (w, h):
            err(f"{rel}: size {im.size}, expected {(w, h)}")
        else:
            colours = len(im.getcolors(maxcolors=1 << 20) or [])
            if colours < 3:
                err(f"{rel}: looks like a flat placeholder ({colours} colours)")
        ok()
    for p in glob.glob(os.path.join(TEX, "**", "*.png"), recursive=True):
        rel = os.path.relpath(p, TEX)
        if rel not in SIZES:
            err(f"unexpected texture not in contract: {rel}")
    for p in glob.glob(os.path.join(TEX, "**", "*.mcmeta"), recursive=True):
        rel = os.path.relpath(p, TEX)[:-7]
        if rel not in ANIMATED:
            err(f"stray mcmeta {rel}")
    icon = os.path.join(ASSETS, "icon.png")
    if not os.path.isfile(icon) or Image.open(icon).size != (128, 128) or Image.open(icon).mode != "RGBA":
        err("icon.png must be 128x128 RGBA")
    else:
        ok()
    # 7. sounds
    sj = load(os.path.join(ASSETS, "sounds.json")) or {}
    if sorted(sj.keys()) != sorted(SOUND_KEYS):
        err(f"sounds.json keys mismatch: extra={set(sj) - set(SOUND_KEYS)} missing={set(SOUND_KEYS) - set(sj)}")
    for key, ev in sj.items():
        if ev.get("subtitle") != f"subtitles.{NS}.{key}":
            err(f"sounds.json {key}: bad subtitle {ev.get('subtitle')}")
        for s in ev.get("sounds", []):
            name = s["name"] if isinstance(s, dict) else s
            ns, p = split(name)
            f = os.path.join(ASSETS, "sounds", p + ".ogg")
            if ns != NS or not os.path.isfile(f):
                err(f"sounds.json {key}: missing file {name}")
            else:
                with open(f, "rb") as fh:
                    if fh.read(4) != b"OggS":
                        err(f"{f}: not an Ogg file")
                if os.path.getsize(f) > 150 * 1024:
                    err(f"{f}: larger than 150 KB")
                ok()
    print(f"{checks} checks passed, {len(errors)} errors")
    for e in errors:
        print("  ERROR:", e)
    return 1 if errors else 0


if __name__ == "__main__":
    sys.exit(main())
