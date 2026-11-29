# THE END OF EVERYTHING: Asset Manifest

Every client asset in `src/main/resources/assets/the_end_of_everything/` is generated procedurally by the
Python scripts in `tools/assets/`. They use deterministic seeds, so running them twice gives byte-identical files.

```
python3 tools/assets/build_all.py              # regenerate everything, then validate
python3 tools/assets/build_all.py --no-sounds  # textures + JSON only
python3 tools/assets/validate.py               # validation only
python3 tools/assets/contact_sheet.py OUT_DIR  # 8x nearest-neighbour preview sheets
```

Requirements: Python 3, Pillow, numpy, and ffmpeg built with libvorbis.

| Script | Produces |
|---|---|
| `pixlib.py` | shared helpers: palettes, tileable noise, Bayer dithering, outlines |
| `gen_blocks.py` | `textures/block/*` |
| `gen_items.py` | `textures/item/*` |
| `gen_entities.py` | `textures/entity/**` |
| `gen_particles.py` | `textures/particle/*` |
| `gen_gui.py` | `textures/gui/*` |
| `gen_icon.py` | `icon.png` |
| `gen_json.py` | blockstates, models, `items/` definitions, `particles/*.json`, `.mcmeta` |
| `gen_sounds.py` | `sounds/**/*.ogg`, `sounds.json` |
| `validate.py` | contract and integrity checks |

## Master palettes

- **Void / black hole:** `#06030b #0f0719 #1a0c2a #26113d #361853 #4a226e #622e8e #7e3fb2 #9d58d4 #bf80ee #e0b4ff`
- **White hole:** `#5a3a12 #8a5a1c #b9822a #e0ab3e #f6cf6a #ffe9a6 #fff6d6 #fffef6`, with cyan accent `#0c3a4f #13607a #1f8fa8 #3fc6e0 #7ff0ff #c8fbff`
- **Ash:** `#5b5464 … #c7c0cd`

All PNGs are RGBA.

## Blocks (16x16, tileable)

Each block has `blockstates/<id>.json` (a single `""` variant), `models/block/<id>.json` and `items/<id>.json`, which points to the block model.

| Block | Model parent | Textures | Notes |
|---|---|---|---|
| ancient_seal | `minecraft:block/cube_bottom_top` | `ancient_seal_top` (animated, 16 frames, frametime 4, interpolated), `ancient_seal_side`, `ancient_seal_bottom` | Carved obsidian with a bevelled frame. The side has a glowing violet hourglass rune. The top has a ring of 12 rune ticks with one bright tick travelling round it, and a sealed eye whose pupil and runes pulse slowly (3.2 s cycle). The bottom is cracked and has a dormant rune. |
| void_stone | `minecraft:block/cube_all` | `void_stone` | Dark grey-violet stone with dark corruption pockets and glowing purple random-walk veins with ember pixels. |
| corrupted_dirt | `minecraft:block/cube_bottom_top` | `corrupted_dirt_top`, `corrupted_dirt_side`, `corrupted_dirt` (bottom) | Dead grey-violet grass with black void holes that have purple rims. The soil is purple-brown, and void drips leak down the side. |
| anomalous_crystal | `minecraft:block/cube_all` | `anomalous_crystal` (animated, 16 frames, frametime 3) | Voronoi facets in purple and cyan with lilac/white edges, a diagonal shimmer band that sweeps across, and twinkling points. |
| singularity_residue | `minecraft:block/cube_all` | `singularity_residue` | Near-black matter with domain-warped swirl bands and faint white/cyan/violet star specks. |
| cosmic_ash | `minecraft:block/cube_all` | `cosmic_ash` | Fine pale grey-violet ash grain with dark specks, pale flecks and violet glints. |

## Items (16x16)

Each item has `models/item/<id>.json` (parent `minecraft:item/generated`) and `items/<id>.json`.

| Item | Notes |
|---|---|
| white_hole_shard | Fang-shaped white-gold crystal with a small chip and cyan-tinted base. Animated with 10 frames: frame 0 is held for 40 ticks, then a glint runs base-to-tip at 2 ticks per frame and the tip twinkles. |
| white_hole_core | Sphere of white light (white → gold → cyan rim) inside a gold cage with cyan rivets. |
| void_essence | Swirling dark-purple droplet with a void-black core and stray wisps. |
| anomaly_detector | Dark violet-metal compass. It has a radar screen and ring, a pink anomaly blip, a violet needle pointing NE and a lanyard loop. |
| anomaly_journal | Worn dark plum leather book with a gold-studded spine, cream page edges, and a white-hole emblem (white core, gold ring, cyan/gold rays). |
| white_hole_bow | Gold/white limbs with a glowing cyan core gem at the grip and a pale-cyan string. `_pulling_0/1/2` show progressively more draw with a nocked cyan energy arrow that has a white head. |

**Bow models.** `white_hole_bow` and `white_hole_bow_pulling_0..2` all use parent `minecraft:item/bow`, and each one also repeats the vanilla
display transforms verbatim, taken from the 1.21.11 client jar.

**Bow item definition.** `items/white_hole_bow.json` mirrors vanilla `assets/minecraft/items/bow.json` from 1.21.11 exactly:
`minecraft:condition` on `minecraft:using_item`, then `minecraft:range_dispatch` on `minecraft:use_duration`
(scale 0.05, fallback `pulling_0`, thresholds 0.65 → `pulling_1` and 0.9 → `pulling_2`).

## Entity textures (transparent billboards, radially symmetric, pixel-stepped falloff)

They are designed for additive-style blending. Alpha falls off in quantised and dithered steps.

| File | Size | Geometry / notes |
|---|---|---|
| entity/black_hole/core.png | 64x64 | Opaque black disc of radius ≈ 24 px, centred at (31.5, 31.5). It has a thin photon ring (white-violet, brighter on the upper-left side for Doppler beaming) and a soft violet glow out to r ≈ 31. |
| entity/black_hole/accretion_disk_1..5.png | 128x128 | Top-down disk. The hole is transparent for r < 22 px (about 0.34 of half-width). Spiral arms are logarithmic. Outer radius per stage is 40 / 46 / 52 / 58 / 63 px, with 2 / 3 / 3 / 4 / 5 arms. Colours by stage: 1 faint violet; 2 purple + magenta; 3 orange-purple turbulent; 4 red/orange with two bright opposed jets; 5 blinding white-violet with 18 streaks. |
| entity/black_hole/lensing_halo.png | 128x128 | Low-alpha (≤ 0.38) bluish-violet ring band peaking at r ≈ 46, with concentric ripples. |
| entity/small_black_hole.png | 32x32 | Black disc of r ≈ 8 with a crackling violet rim and 9 jagged lightning spikes. |
| entity/white_hole/core.png | 64x64 | Opaque white-to-gold sphere of r ≈ 19.5 with a flickering gold corona out to the edge. |
| entity/white_hole/corona_1..6.png | 128x128 | Radiating rays. Reach per stage is 30 / 38 / 46 / 53 / 59 / 63 px, with 8 / 12 / 16 / 22 / 28 / 36 rays. Stages 1–3 are white-gold, 4–5 add cyan rays, and 6 adds cyan and magenta for prismatic rays. The centre is soft and bright. |
| entity/energy_projectile.png | 32x32 | Cyan-white orb centred at (20.5, 15.5), r ≈ 5.5, with a tapering tail toward **−X** (left). Rotate the quad so +X points along the direction of travel. |
| entity/collision_flash.png | 128x128 | White starburst for Cosmic Rebirth: a hot core, 4 long and 4 diagonal spikes, 24 random thin rays, and a lavender halo. |

## Particles (8x8, 4 frames: `_0` = birth to `_3` = end of life)

Each particle has `particles/<id>.json` → `{"textures": ["the_end_of_everything:<id>_0", … "_3"]}`, so it works with `SpriteProvider.setSpriteForAge`.

| Particle | Look |
|---|---|
| void_particle | Purple wisp with a curling tail that thins and darkens. |
| gravity_distortion | Pale lavender ring that expands (r 1.6 → 3.5) and fades. |
| white_spark | White/gold 4-point sparkle that shrinks to a dim ember. |
| cosmic_flash | 8-point white-lavender star burst that collapses. |
| energy_trail | Diagonal cyan streak with a white head that shortens. |
| corruption_spore | Dark violet speck with a violet highlight that shrinks. |

## GUI

### gui/journal.png (256x256)

This is an open book: a plum leather cover with stitching and gold corner fittings, parchment pages with gutter shading, stacked page edges, violet ink ornaments, and a violet bookmark ribbon below the book. Pixels outside the book are transparent. All rectangles below are given as x, y, w, h in texture pixels:

| Region | Rect |
|---|---|
| Whole book (cover) | 4, 3, 248, 196 (ribbon hangs down to y ≈ 209) |
| Both pages | **13, 10, 230, 180** |
| Left page | 13, 10, 115, 180 |
| Right page | 128, 10, 115, 180 (spine fold at x = 127/128) |
| Left page safe text area | **21, 18, 99, 162** |
| Right page safe text area | **136, 18, 99, 162** |

Draw it with `drawTexture(..., u=0, v=0, 256, 256)`. The ornaments (header diamond at y ≈ 11–14, footer at y ≈ 183, corner ticks) are outside the safe text rectangles.

### Other GUI textures

| File | Size | Layout |
|---|---|---|
| gui/bow_charge_bar.png | 128x16 | **y 0–7: empty bar.** It has an ornate gold-railed frame, diamond end caps with violet gems, and a dark starry channel. **y 8–15: filled bar.** The frame is identical, the caps have white gems, and the channel glows cyan → white → gold. The channel interior spans x 4–123 and y 2–5 within each row. Draw the empty row, then the full row clipped to the charge width. |
| gui/stage_icons.png | 96x16 | Six 16x16 cells. Stage *n* (1-based) is at u = (n−1)·16. Each cell is a round sigil with a Roman numeral I–VI, coloured to match the disk stages: violet, magenta, orange, red, white-violet, and cyan-white for VI. Stages IV–VI have ray pips. |
| gui/detector_overlay.png | 64x64 | Radar HUD ring. It has a tinted glass disc, an outer violet ring with 24 ticks, range rings at r 10 and 20, a dashed crosshair, a violet sweep wedge whose leading edge points straight up (rotate for animation), a cyan top marker, a centre dot and two pink blips. The centre is (31.5, 31.5). |

## Mod icon

`icon.png` is 128x128. It was drawn at 64x64 and upscaled 2x (nearest). It shows a floating grass/dirt/stone island with a tree whose blocks are being pulled into a lensed black hole with a fiery tilted accretion disk, plus a gold/cyan white-hole spark in the bottom-right.

## Sounds

All sounds are original numpy synthesis (sine/FM/noise layers, FFT filters, tanh drive, convolution reverb). They are mono, 44.1 kHz, Ogg Vorbis q4, and every file is under 60 KB. `sounds.json` entries use `"stream": false` and subtitle `subtitles.the_end_of_everything.<key>`.

| Event key | File(s) | Length | Design |
|---|---|---|---|
| black_hole.hum | black_hole/hum | 6.0 s | Seamless loop: 19/38/57/76.5 Hz drone (integer cycles per loop) plus periodic sub-rumble and a faint shimmer. |
| black_hole.roar | black_hole/roar | 3.2 s | Detuned saw growl with a falling pitch, roaring noise sweep, sub and distortion. |
| black_hole.consume | black_hole/consume1–3 | 0.7–0.9 s | Rising suck noise, falling tone, bit-crushed crunch and implosion thump. |
| black_hole.hit | black_hole/hit | 0.6 s | Click, sub drop and FM zap, distorted. |
| black_hole.spawn | black_hole/spawn | 3.4 s | Tearing noise sweep with crackles and a dissonant swell, then a boom. |
| small_black_hole.ambient | small_black_hole/ambient | 2.6 s | Warbling FM hum with crackles. |
| small_black_hole.hurt | small_black_hole/hurt | 0.45 s | Distorted falling chirp. |
| small_black_hole.death | small_black_hole/death | 1.6 s | Pop and click, then a high shimmer cascade. |
| white_hole.ambient | white_hole/ambient1, ambient2 | 4.2 s | Formant "aah" choir chords (A add9 / G add9) with bell sparkles. |
| white_hole.tame | white_hole/tame | 1.8 s | Rising C-E-G-C bell arpeggio with a soft choir. |
| white_hole.evolve | white_hole/evolve | 3.4 s | Swelling D-major choir with bright noise and bells at the peak. |
| white_hole.eject | white_hole/eject | 1.1 s | Band-pass noise whoosh with a rising tone. |
| seal.break | seal/break | 2.8 s | Stone crack cluster, deep boom and rubble tail. |
| anomaly.whisper | anomaly/whisper1, whisper2 | 2.6 s | Unvoiced moving formants with syllable envelopes and sibilants in heavy reverb. |
| anomaly.rumble | anomaly/rumble | 4.2 s | Sub-130 Hz earthquake noise, 31 Hz tone and rattles. |
| countdown.pulse | countdown/pulse | 0.6 s | Low double "lub-dub" thump. |
| bow.charge | bow/charge | 1.6 s | Saw hum rising two octaves with faster tremolo and shimmer. |
| bow.shoot | bow/shoot | 0.55 s | Bright falling zap, click and a sparkle triad. |
| cosmic_rebirth | event/cosmic_rebirth | 5.2 s | Massive D-major choir crescendo over a sub boom, with a noise swell, sizzle and a bell shower. |
| cosmic_event | event/cosmic_event | 3.0 s | Alternating A#/A alarm, ring-modulated, over a wavering low drone. |
