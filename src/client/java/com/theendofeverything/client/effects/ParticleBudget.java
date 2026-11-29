package com.theendofeverything.client.effects;

import com.theendofeverything.config.ConfigManager;
import net.minecraft.client.MinecraftClient;
import net.minecraft.particle.ParticleEffect;

/** Caps the number of ambient mod particles spawned per client tick (config). */
public final class ParticleBudget {
	private static int remaining;

	private ParticleBudget() {
	}

	public static void reset() {
		remaining = ConfigManager.get().clientMaxParticlesPerTick;
	}

	/** Scales a desired count by the configured multiplier. */
	public static int scaled(double desired) {
		double value = desired * ConfigManager.get().clientParticleMultiplier;
		int whole = (int) value;
		if (Math.random() < value - whole) {
			whole++;
		}
		return whole;
	}

	public static boolean spawn(ParticleEffect effect, double x, double y, double z, double vx, double vy, double vz) {
		MinecraftClient client = MinecraftClient.getInstance();
		if (remaining <= 0 || client.world == null) {
			return false;
		}
		remaining--;
		client.world.addParticleClient(effect, x, y, z, vx, vy, vz);
		return true;
	}
}
