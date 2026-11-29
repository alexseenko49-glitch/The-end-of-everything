"""Regenerate every client asset, then validate.  usage: python3 tools/assets/build_all.py [--no-sounds]"""
import sys
import gen_blocks
import gen_items
import gen_entities
import gen_particles
import gen_gui
import gen_icon
import gen_json
import validate

if __name__ == "__main__":
    gen_blocks.build()
    gen_items.build()
    gen_entities.build()
    gen_particles.build()
    gen_gui.build()
    gen_icon.build()
    gen_json.build()
    if "--no-sounds" not in sys.argv:
        import gen_sounds
        gen_sounds.build()
    sys.exit(validate.main())
