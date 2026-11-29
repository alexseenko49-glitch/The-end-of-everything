package com.theendofeverything.blackhole;

import com.theendofeverything.effects.ModDamageTypes;
import com.theendofeverything.entities.BlackHoleEntity;
import com.theendofeverything.entities.EnergyProjectileEntity;
import com.theendofeverything.entities.WhiteHoleEntity;
import com.theendofeverything.registry.ModParticles;
import com.theendofeverything.registry.ModTags;
import com.theendofeverything.sounds.ModSounds;
import net.minecraft.entity.Entity;
import net.minecraft.entity.ExperienceOrbEntity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.boss.WitherEntity;
import net.minecraft.entity.boss.dragon.EnderDragonEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.ProjectileEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.List;

/**
 * Applies the black hole's gravity: pulls entities towards the core (strength by stage and
 * distance) and destroys what crosses the event horizon. Players take heavy void damage instead
 * of being deleted; creative/spectator players, the white hole and immune types are ignored.
 * Energy projectiles are pulled but never consumed here (their hit test is separate).
 */
public final class GravityHandler {
	/** Above this pull radius the loaded-entity list is iterated instead of a box query. */
	private static final double BOX_QUERY_LIMIT = 96;

	private GravityHandler() {
	}

	public static void apply(ServerWorld world, Vec3d center, BlackHoleStage stage, double radiusMultiplier, double pullMultiplier, long tick) {
		double pullRadius = stage.pullRadius(radiusMultiplier);
		double coreRadius = stage.coreRadius();
		double base = stage.basePull() * pullMultiplier;
		double pullSq = pullRadius * pullRadius;

		// Players every tick (smooth), everything else every other tick with doubled strength.
		for (ServerPlayerEntity player : world.getPlayers()) {
			if (!stage.pullsMobs() || player.isCreative() || player.isSpectator() || !player.isAlive()) {
				continue;
			}
			Vec3d body = player.getEntityPos().add(0, player.getHeight() * 0.5, 0);
			double distSq = body.squaredDistanceTo(center);
			if (distSq > pullSq) {
				continue;
			}
			double dist = Math.sqrt(distSq);
			if (dist <= coreRadius) {
				if (tick % 10 == 0) {
					player.damage(world, ModDamageTypes.blackHole(world), 6.0f + stage.level() * 2.0f);
				}
			}
			double accel = HitMath.pullAcceleration(base, dist, pullRadius) * 0.55;
			if (dist > 0.01) {
				Vec3d dir = center.subtract(body).multiply(1.0 / dist);
				player.addVelocity(dir.multiply(accel));
				player.knockedBack = true;
				if (player.fallDistance > 0 && dir.y > 0) {
					player.fallDistance = 0;
				}
			}
		}
		if (tick % 2 != 0) {
			return;
		}

		List<Entity> targets = new ArrayList<>();
		if (pullRadius <= BOX_QUERY_LIMIT) {
			targets.addAll(world.getOtherEntities(null, Box.of(center, pullRadius * 2, pullRadius * 2, pullRadius * 2), e -> !(e instanceof PlayerEntity)));
		} else {
			for (Entity e : world.iterateEntities()) {
				if (!(e instanceof PlayerEntity) && e.squaredDistanceTo(center) <= pullSq) {
					targets.add(e);
				}
			}
		}
		int consumedThisTick = 0;
		for (Entity entity : targets) {
			if (!entity.isAlive() || isImmune(entity)) {
				continue;
			}
			boolean loose = entity instanceof ItemEntity || entity instanceof ExperienceOrbEntity || entity instanceof ProjectileEntity;
			if (!loose && !stage.pullsMobs()) {
				continue;
			}
			Vec3d body = entity.getEntityPos().add(0, entity.getHeight() * 0.5, 0);
			double dist = body.distanceTo(center);
			if (dist > pullRadius) {
				continue;
			}
			if (dist <= coreRadius && !(entity instanceof EnergyProjectileEntity)) {
				consume(world, entity, consumedThisTick++ < 4);
				continue;
			}
			double accel = HitMath.pullAcceleration(base, dist, pullRadius) * 2.0 * (loose ? 1.5 : 1.0);
			if (dist > 0.01) {
				entity.addVelocity(center.subtract(body).multiply(accel / dist));
				if (entity instanceof LivingEntity living) {
					living.fallDistance = 0;
				}
			}
		}
	}

	public static boolean isImmune(Entity entity) {
		return entity instanceof BlackHoleEntity || entity instanceof WhiteHoleEntity || entity.getType().isIn(ModTags.BLACK_HOLE_IMMUNE_ENTITIES)
			|| entity.hasVehicle() || entity instanceof EnderDragonEntity || entity instanceof WitherEntity;
	}

	private static void consume(ServerWorld world, Entity entity, boolean effects) {
		if (effects) {
			world.spawnParticles(ModParticles.VOID_PARTICLE, entity.getX(), entity.getY(), entity.getZ(), 6, 0.3, 0.3, 0.3, 0.1);
			world.playSound(null, entity.getX(), entity.getY(), entity.getZ(), ModSounds.BLACK_HOLE_CONSUME, SoundCategory.HOSTILE, 1.5f, 0.8f + world.random.nextFloat() * 0.4f);
		}
		if (entity instanceof LivingEntity living) {
			living.damage(world, ModDamageTypes.blackHole(world), 1000.0f);
			if (living.isAlive()) {
				living.discard();
			}
		} else {
			entity.discard();
		}
	}
}
