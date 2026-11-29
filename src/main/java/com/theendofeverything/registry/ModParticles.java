package com.theendofeverything.registry;

import com.theendofeverything.TheEndOfEverything;
import net.fabricmc.fabric.api.particle.v1.FabricParticleTypes;
import net.minecraft.particle.SimpleParticleType;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;

/** Simple particle types; client factories live in {@code client.particle}. */
public final class ModParticles {
	public static final SimpleParticleType VOID_PARTICLE = register("void_particle", false);
	public static final SimpleParticleType GRAVITY_DISTORTION = register("gravity_distortion", true);
	public static final SimpleParticleType WHITE_SPARK = register("white_spark", true);
	public static final SimpleParticleType COSMIC_FLASH = register("cosmic_flash", true);
	public static final SimpleParticleType ENERGY_TRAIL = register("energy_trail", false);
	public static final SimpleParticleType CORRUPTION_SPORE = register("corruption_spore", false);

	private ModParticles() {
	}

	private static SimpleParticleType register(String name, boolean alwaysShow) {
		return Registry.register(Registries.PARTICLE_TYPE, TheEndOfEverything.id(name), FabricParticleTypes.simple(alwaysShow));
	}

	public static void init() {
	}
}
