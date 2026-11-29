package com.theendofeverything.client.particle;

import com.theendofeverything.registry.ModParticles;
import net.fabricmc.fabric.api.client.particle.v1.ParticleFactoryRegistry;

/** Client particle factories (sprite sets come from assets/the_end_of_everything/particles/*.json). */
public final class ModParticleFactories {
	private ModParticleFactories() {
	}

	public static void init() {
		ParticleFactoryRegistry registry = ParticleFactoryRegistry.getInstance();
		registry.register(ModParticles.VOID_PARTICLE, sprites -> new AnomalyParticle.Factory(sprites, AnomalyParticle.Kind.VOID));
		registry.register(ModParticles.GRAVITY_DISTORTION, sprites -> new AnomalyParticle.Factory(sprites, AnomalyParticle.Kind.GRAVITY));
		registry.register(ModParticles.WHITE_SPARK, sprites -> new AnomalyParticle.Factory(sprites, AnomalyParticle.Kind.SPARK));
		registry.register(ModParticles.COSMIC_FLASH, sprites -> new AnomalyParticle.Factory(sprites, AnomalyParticle.Kind.FLASH));
		registry.register(ModParticles.ENERGY_TRAIL, sprites -> new AnomalyParticle.Factory(sprites, AnomalyParticle.Kind.TRAIL));
		registry.register(ModParticles.CORRUPTION_SPORE, sprites -> new AnomalyParticle.Factory(sprites, AnomalyParticle.Kind.SPORE));
	}
}
