package com.theendofeverything.client.particle;

import net.minecraft.client.particle.BillboardParticle;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleFactory;
import net.minecraft.client.particle.SpriteProvider;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.particle.SimpleParticleType;
import net.minecraft.util.math.random.Random;

/**
 * One configurable full-bright billboard particle class backing all six mod particle types.
 * Behaviour (lifetime, size curve, motion, colour) is chosen by {@link Kind}.
 */
public class AnomalyParticle extends BillboardParticle {
	public enum Kind {
		VOID,
		GRAVITY,
		SPARK,
		FLASH,
		TRAIL,
		SPORE
	}

	private final SpriteProvider sprites;
	private final Kind kind;
	private final float baseScale;

	protected AnomalyParticle(ClientWorld world, double x, double y, double z, double vx, double vy, double vz, SpriteProvider sprites, Kind kind) {
		super(world, x, y, z, vx, vy, vz, sprites.getFirst());
		this.sprites = sprites;
		this.kind = kind;
		this.collidesWithWorld = false;
		this.gravityStrength = 0f;
		switch (kind) {
			case VOID -> {
				this.maxAge = 30 + this.random.nextInt(25);
				this.baseScale = 0.12f + this.random.nextFloat() * 0.1f;
				this.setVelocity(vx + (this.random.nextFloat() - 0.5) * 0.02, vy, vz + (this.random.nextFloat() - 0.5) * 0.02);
				this.velocityMultiplier = 0.92f;
				this.setColor(0.55f + this.random.nextFloat() * 0.2f, 0.2f, 0.85f);
			}
			case GRAVITY -> {
				this.maxAge = 30 + this.random.nextInt(20);
				this.baseScale = 0.25f + this.random.nextFloat() * 0.25f;
				this.setVelocity(vx, vy, vz);
				this.velocityMultiplier = 1.0f;
				this.setColor(0.8f, 0.75f, 1.0f);
				this.alpha = 0.6f;
			}
			case SPARK -> {
				this.maxAge = 18 + this.random.nextInt(14);
				this.baseScale = 0.08f + this.random.nextFloat() * 0.08f;
				this.setVelocity(vx, vy, vz);
				this.velocityMultiplier = 0.9f;
				this.setColor(1.0f, 1.0f, 0.95f);
			}
			case FLASH -> {
				this.maxAge = 10;
				this.baseScale = 3.5f;
				this.setVelocity(0, 0, 0);
				this.velocityMultiplier = 0f;
			}
			case TRAIL -> {
				this.maxAge = 10 + this.random.nextInt(6);
				this.baseScale = 0.18f;
				boolean color = vx >= 0 && vx <= 1 && vy >= 0 && vy <= 1 && vz >= 0 && vz <= 1 && vx + vy + vz > 0.05;
				if (color) {
					this.setColor((float) vx, (float) vy, (float) vz);
					this.setVelocity(0, 0, 0);
				} else {
					this.setColor(0.6f, 0.95f, 1.0f);
					this.setVelocity(vx, vy, vz);
				}
				this.velocityMultiplier = 0.85f;
			}
			default -> {
				this.maxAge = 60 + this.random.nextInt(40);
				this.baseScale = 0.07f + this.random.nextFloat() * 0.06f;
				this.setVelocity((this.random.nextFloat() - 0.5) * 0.01, 0.01 + this.random.nextFloat() * 0.01, (this.random.nextFloat() - 0.5) * 0.01);
				this.velocityMultiplier = 0.99f;
				this.setColor(0.45f + this.random.nextFloat() * 0.2f, 0.9f, 0.5f + this.random.nextFloat() * 0.3f);
			}
		}
		this.scale = baseScale;
		this.updateSprite(sprites);
	}

	@Override
	public void tick() {
		super.tick();
		if (this.dead) {
			return;
		}
		this.updateSprite(sprites);
		float life = this.age / (float) this.maxAge;
		switch (kind) {
			case VOID -> {
				this.scale = baseScale * (1f - life * 0.7f);
				this.alpha = 1f - life * life;
			}
			case GRAVITY -> {
				this.scale = baseScale * (0.6f + life);
				this.alpha = 0.6f * (1f - life);
			}
			case SPARK, TRAIL -> {
				this.scale = baseScale * (1f - life);
				this.alpha = 1f - life * 0.5f;
			}
			case FLASH -> {
				this.scale = baseScale * (0.6f + life * 0.8f);
				this.alpha = 1f - life;
			}
			default -> {
				this.velocityX += (this.random.nextFloat() - 0.5) * 0.002;
				this.velocityZ += (this.random.nextFloat() - 0.5) * 0.002;
				this.alpha = life < 0.2f ? life * 5f : 1f - (life - 0.2f) / 0.8f;
			}
		}
	}

	@Override
	protected RenderType getRenderType() {
		return RenderType.PARTICLE_ATLAS_TRANSLUCENT;
	}

	@Override
	protected int getBrightness(float tint) {
		return 0xF000F0;
	}

	/** Factory bound to a sprite set and a behaviour kind. */
	public record Factory(SpriteProvider sprites, Kind kind) implements ParticleFactory<SimpleParticleType> {
		@Override
		public Particle createParticle(SimpleParticleType type, ClientWorld world, double x, double y, double z, double vx, double vy, double vz, Random random) {
			return new AnomalyParticle(world, x, y, z, vx, vy, vz, sprites, kind);
		}
	}
}
