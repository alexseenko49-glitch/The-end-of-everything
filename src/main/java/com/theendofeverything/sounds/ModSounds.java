package com.theendofeverything.sounds;

import com.theendofeverything.TheEndOfEverything;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.Identifier;

/** All custom sound events. Sound files and {@code sounds.json} are provided by the asset pack. */
public final class ModSounds {
	public static final SoundEvent BLACK_HOLE_HUM = register("black_hole.hum");
	public static final SoundEvent BLACK_HOLE_ROAR = register("black_hole.roar");
	public static final SoundEvent BLACK_HOLE_CONSUME = register("black_hole.consume");
	public static final SoundEvent BLACK_HOLE_HIT = register("black_hole.hit");
	public static final SoundEvent BLACK_HOLE_SPAWN = register("black_hole.spawn");
	public static final SoundEvent SMALL_BLACK_HOLE_AMBIENT = register("small_black_hole.ambient");
	public static final SoundEvent SMALL_BLACK_HOLE_HURT = register("small_black_hole.hurt");
	public static final SoundEvent SMALL_BLACK_HOLE_DEATH = register("small_black_hole.death");
	public static final SoundEvent WHITE_HOLE_AMBIENT = register("white_hole.ambient");
	public static final SoundEvent WHITE_HOLE_TAME = register("white_hole.tame");
	public static final SoundEvent WHITE_HOLE_EVOLVE = register("white_hole.evolve");
	public static final SoundEvent WHITE_HOLE_EJECT = register("white_hole.eject");
	public static final SoundEvent SEAL_BREAK = register("seal.break");
	public static final SoundEvent ANOMALY_WHISPER = register("anomaly.whisper");
	public static final SoundEvent ANOMALY_RUMBLE = register("anomaly.rumble");
	public static final SoundEvent COUNTDOWN_PULSE = register("countdown.pulse");
	public static final SoundEvent BOW_CHARGE = register("bow.charge");
	public static final SoundEvent BOW_SHOOT = register("bow.shoot");
	public static final SoundEvent COSMIC_REBIRTH = register("cosmic_rebirth");
	public static final SoundEvent COSMIC_EVENT = register("cosmic_event");

	private ModSounds() {
	}

	private static SoundEvent register(String path) {
		Identifier id = TheEndOfEverything.id(path);
		return Registry.register(Registries.SOUND_EVENT, id, SoundEvent.of(id));
	}

	public static void init() {
		// class loading registers everything
	}
}
