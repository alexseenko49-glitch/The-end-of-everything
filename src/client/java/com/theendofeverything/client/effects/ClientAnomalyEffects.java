package com.theendofeverything.client.effects;

import com.theendofeverything.client.networking.ClientAnomalyState;
import com.theendofeverything.config.ConfigManager;
import com.theendofeverything.data.WorldPhase;
import com.theendofeverything.networking.CosmicFxPayload;
import com.theendofeverything.networking.WorldStatePayload;
import com.theendofeverything.registry.ModParticles;
import com.theendofeverything.sounds.ModSounds;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;

/**
 * Client-only ambience driven by the synced catastrophe state: countdown particles and sounds,
 * sky/fog tint intensity, camera wobble/shake near the black hole, gravity distortion particles,
 * the white-hole absorption beam and one-shot flashes (rebirth, bow hit, stage up).
 *
 * <p>Values are smoothed per tick; mixins ({@code ClientWorldMixin}, {@code GameRendererMixin}) and
 * the HUD read them through the static getters.</p>
 */
public final class ClientAnomalyEffects {
	private static final Random RANDOM = Random.create();
	private static float tint;
	private static float lastTint;
	private static float wobble;
	private static float shake;
	private static float impulse;
	private static int flashTicks;
	private static int flashMax = 1;
	private static int flashColor = 0xFFFFFF;
	private static Vec3d rebirthPos;
	private static int rebirthTicks;
	private static int nextWhisper = 200;
	private static int nextRumble = 300;

	private ClientAnomalyEffects() {
	}

	public static void reset() {
		tint = lastTint = wobble = shake = impulse = 0;
		flashTicks = 0;
		rebirthPos = null;
		rebirthTicks = 0;
	}

	public static void tick(MinecraftClient client) {
		ClientAnomalyState.tick();
		ParticleBudget.reset();
		lastTint = tint;
		if (flashTicks > 0) {
			flashTicks--;
		}
		if (rebirthTicks > 0) {
			rebirthTicks--;
		}
		impulse *= 0.85f;
		ClientPlayerEntity player = client.player;
		if (player == null || client.world == null || client.isPaused()) {
			return;
		}
		WorldPhase phase = ClientAnomalyState.phase();
		float targetTint = 0f;
		float targetWobble = 0f;
		float targetShake = 0f;
		if (phase == WorldPhase.COUNTDOWN) {
			float p = ClientAnomalyState.countdownProgress();
			targetTint = 0.15f + p * 0.45f;
			targetWobble = p * 1.6f;
			countdownAmbience(client, player, p);
		} else if (phase.hasBlackHole() && ClientAnomalyState.blackHoleVisible()) {
			WorldStatePayload s = ClientAnomalyState.state();
			Vec3d center = ClientAnomalyState.blackHolePos();
			double dist = player.getEntityPos().distanceTo(center);
			float near = (float) MathHelper.clamp(1.0 - dist / (s.pullRadius() * 1.5 + 32), 0, 1);
			float global = s.stage() >= 4 ? 0.35f + (s.stage() - 4) * 0.2f : 0.12f * s.stage();
			targetTint = Math.min(0.85f, Math.max(global, near * (0.4f + s.stage() * 0.1f)));
			targetShake = near * near * (0.4f + s.stage() * 0.35f);
			targetWobble = near * 0.8f;
			blackHoleAmbience(client, player, s, center, dist, near);
		} else if (phase.hasBlackHole()) {
			targetTint = 0.2f;
		}
		if (!ConfigManager.get().screenEffects) {
			targetWobble = 0;
			targetShake = 0;
		}
		tint += (targetTint - tint) * 0.03f;
		wobble += (targetWobble - wobble) * 0.05f;
		shake += (targetShake - shake) * 0.1f;
	}

	private static void countdownAmbience(MinecraftClient client, ClientPlayerEntity player, float p) {
		if (client.world.getTime() % 4 == 0) {
			int count = ParticleBudget.scaled(1 + p * 8);
			for (int i = 0; i < count; i++) {
				double angle = RANDOM.nextDouble() * Math.PI * 2;
				double r = 3 + RANDOM.nextDouble() * 9;
				double x = player.getX() + Math.cos(angle) * r;
				double y = player.getY() + RANDOM.nextDouble() * 4 - 0.5;
				double z = player.getZ() + Math.sin(angle) * r;
				ParticleBudget.spawn(RANDOM.nextBoolean() ? ModParticles.VOID_PARTICLE : ModParticles.CORRUPTION_SPORE, x, y, z, 0, 0.01, 0);
			}
		}
		int left = ClientAnomalyState.countdownLeft();
		int pulseEvery = left < 200 ? 20 : left < 1200 ? 60 : 120;
		if (left % pulseEvery == 0) {
			play(client, ModSounds.COUNTDOWN_PULSE, 0.4f + p * 0.6f, 0.8f + p * 0.4f);
		}
		if (--nextWhisper <= 0) {
			play(client, ModSounds.ANOMALY_WHISPER, 0.3f + p * 0.5f, 0.8f + RANDOM.nextFloat() * 0.4f);
			nextWhisper = (int) (160 + RANDOM.nextInt(300) * (1.2f - p));
		}
		if (--nextRumble <= 0) {
			if (RANDOM.nextFloat() < 0.3f + p) {
				play(client, ModSounds.ANOMALY_RUMBLE, 0.4f + p * 0.6f, 0.7f);
				impulse += 0.5f + p;
			}
			nextRumble = 200 + RANDOM.nextInt(300);
		}
	}

	private static void blackHoleAmbience(MinecraftClient client, ClientPlayerEntity player, WorldStatePayload s, Vec3d center, double dist, float near) {
		if (near > 0 && client.world.getTime() % 3 == 0) {
			int count = ParticleBudget.scaled(near * 6);
			for (int i = 0; i < count; i++) {
				double x = player.getX() + (RANDOM.nextDouble() - 0.5) * 16;
				double y = player.getY() + (RANDOM.nextDouble() - 0.3) * 8;
				double z = player.getZ() + (RANDOM.nextDouble() - 0.5) * 16;
				Vec3d dir = center.subtract(x, y, z).normalize().multiply(0.15);
				ParticleBudget.spawn(ModParticles.GRAVITY_DISTORTION, x, y, z, dir.x, dir.y, dir.z);
			}
		}
		if (s.stage() >= 2 && dist < s.radius() * 1.8 + 16 && client.world.getTime() % 5 == 0) {
			int count = ParticleBudget.scaled(3);
			for (int i = 0; i < count; i++) {
				ParticleBudget.spawn(ModParticles.CORRUPTION_SPORE, player.getX() + (RANDOM.nextDouble() - 0.5) * 20,
					player.getY() + RANDOM.nextDouble() * 6, player.getZ() + (RANDOM.nextDouble() - 0.5) * 20, 0, 0.01, 0);
			}
		}
		if (s.absorbing()) {
			Vec3d white = new Vec3d(s.whiteX(), s.whiteY(), s.whiteZ());
			Vec3d delta = center.subtract(white);
			int count = ParticleBudget.scaled(6);
			for (int i = 0; i < count; i++) {
				Vec3d p = white.add(delta.multiply(RANDOM.nextDouble()));
				ParticleBudget.spawn(ModParticles.WHITE_SPARK, p.x, p.y, p.z, delta.x * 0.02, delta.y * 0.02, delta.z * 0.02);
			}
		}
		if (client.world.getTime() % 200 == 0 && near > 0.2f) {
			play(client, ModSounds.ANOMALY_RUMBLE, near, 0.6f);
		}
	}

	private static void play(MinecraftClient client, SoundEvent sound, float volume, float pitch) {
		client.getSoundManager().play(PositionedSoundInstance.ambient(sound, pitch, volume));
	}

	public static void onFx(CosmicFxPayload fx) {
		switch (fx.kind()) {
			case CosmicFxPayload.REBIRTH_FLASH -> {
				flash(100, 0xFFFFFF);
				rebirthPos = new Vec3d(fx.x(), fx.y(), fx.z());
				rebirthTicks = 120;
				impulse += 4f;
			}
			case CosmicFxPayload.BLACK_HOLE_HIT -> {
				flash(8, 0xD9B3FF);
				impulse += 1.5f;
			}
			case CosmicFxPayload.STAGE_UP -> {
				flash(30, 0x6A1B9A);
				impulse += 3f;
			}
			case CosmicFxPayload.SEAL_BROKEN -> {
				flash(20, 0x8E24AA);
				impulse += 2.5f;
			}
			case CosmicFxPayload.COSMIC_EVENT -> {
				flash(12, 0xB388FF);
				impulse += 0.8f;
			}
			default -> {
			}
		}
	}

	private static void flash(int ticks, int color) {
		flashTicks = ticks;
		flashMax = ticks;
		flashColor = color;
	}

	// ------------------------------------------------------------------ getters for mixins/HUD
	/** 0..1 sky/fog darkening & purple tint. */
	public static float tint(float tickDelta) {
		return MathHelper.lerp(tickDelta, lastTint, tint);
	}

	/** Current tint without interpolation (environment attributes are evaluated per tick). */
	public static float tint() {
		return tint;
	}

	/** Roll wobble in degrees. */
	public static float wobbleDegrees(float time) {
		return (float) (Math.sin(time * 0.07) * wobble + Math.sin(time * 0.173) * wobble * 0.4);
	}

	/** Camera shake magnitude (degrees). */
	public static float shake() {
		return ConfigManager.get().screenEffects ? shake + impulse : 0f;
	}

	public static float flashAlpha(float tickDelta) {
		if (flashTicks <= 0) {
			return 0f;
		}
		return MathHelper.clamp((flashTicks - tickDelta) / flashMax, 0f, 1f);
	}

	public static int flashColor() {
		return flashColor;
	}

	public static Vec3d rebirthPos() {
		return rebirthTicks > 0 ? rebirthPos : null;
	}

	/** 0..1 progress of the rebirth flash billboard. */
	public static float rebirthProgress(float tickDelta) {
		return rebirthTicks <= 0 ? 1f : 1f - (rebirthTicks - tickDelta) / 120f;
	}
}
