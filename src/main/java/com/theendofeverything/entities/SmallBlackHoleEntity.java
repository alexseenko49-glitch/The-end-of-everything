package com.theendofeverything.entities;

import com.theendofeverything.config.ConfigManager;
import com.theendofeverything.data.JournalEntry;
import com.theendofeverything.registry.ModParticles;
import com.theendofeverything.sounds.ModSounds;
import com.theendofeverything.world.JournalManager;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.attribute.DefaultAttributeContainer;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.damage.DamageTypes;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.data.TrackedDataHandlerRegistry;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.registry.tag.DamageTypeTags;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.storage.ReadView;
import net.minecraft.storage.WriteView;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/**
 * A small, unstable black hole. 20 HP (a diamond sword kills it in exactly three normal hits),
 * hovers without gravity, weakly pulls nearby item entities, and collapses on its own after its
 * lifetime. Drops one White Hole Shard (+ chance of Void Essence) through its loot table.
 */
public class SmallBlackHoleEntity extends MobEntity {
	private static final TrackedData<Float> COLLAPSE = DataTracker.registerData(SmallBlackHoleEntity.class, TrackedDataHandlerRegistry.FLOAT);
	public static final int COLLAPSE_TICKS = 200;
	private static final double PULL_RADIUS = 6.0;

	private int lifeTicks;
	private Vec3d anchor;

	public SmallBlackHoleEntity(EntityType<? extends SmallBlackHoleEntity> type, World world) {
		super(type, world);
		this.setNoGravity(true);
		this.experiencePoints = 10;
	}

	public static DefaultAttributeContainer.Builder createAttributes() {
		return MobEntity.createMobAttributes()
			.add(EntityAttributes.MAX_HEALTH, 20.0)
			.add(EntityAttributes.MOVEMENT_SPEED, 0.0)
			.add(EntityAttributes.KNOCKBACK_RESISTANCE, 1.0)
			.add(EntityAttributes.FOLLOW_RANGE, 16.0);
	}

	@Override
	protected void initDataTracker(DataTracker.Builder builder) {
		super.initDataTracker(builder);
		builder.add(COLLAPSE, 0.0f);
	}

	/** 0 while stable, rising to 1 while collapsing at the end of its life (renderer shrinks it). */
	public float getCollapseProgress() {
		return this.dataTracker.get(COLLAPSE);
	}

	@Override
	public void tick() {
		super.tick();
		if (!(this.getEntityWorld() instanceof ServerWorld world) || !this.isAlive()) {
			return;
		}
		if (anchor == null) {
			anchor = this.getEntityPos();
		}
		lifeTicks++;
		int lifetime = ConfigManager.get().smallHoleLifetimeTicks;
		int left = lifetime - lifeTicks;
		if (left <= COLLAPSE_TICKS) {
			this.dataTracker.set(COLLAPSE, Math.min(1f, 1f - left / (float) COLLAPSE_TICKS));
			if (left <= 0) {
				world.spawnParticles(ModParticles.VOID_PARTICLE, getX(), getBodyY(0.5), getZ(), 30, 0.4, 0.4, 0.4, 0.15);
				world.playSound(null, getX(), getY(), getZ(), ModSounds.SMALL_BLACK_HOLE_DEATH, SoundCategory.HOSTILE, 1.0f, 1.4f);
				this.discard();
				return;
			}
		}
		// Hover: slowly bob around the anchor point.
		double targetY = anchor.y + Math.sin(this.age * 0.05) * 0.35;
		Vec3d v = this.getVelocity();
		this.setVelocity(v.x * 0.5 + (anchor.x - getX()) * 0.02, (targetY - getY()) * 0.08, v.z * 0.5 + (anchor.z - getZ()) * 0.02);

		if (this.age % 2 == 0) {
			pullItems(world);
		}
		if (this.age % 8 == 0) {
			world.spawnParticles(ModParticles.VOID_PARTICLE, getX(), getBodyY(0.5), getZ(), 2, 0.6, 0.6, 0.6, 0.02);
		}
		if (this.age % 40 == 0) {
			for (ServerPlayerEntity player : world.getPlayers(p -> p.squaredDistanceTo(this) < 24 * 24)) {
				JournalManager.unlock(player, JournalEntry.SMALL_HOLES);
			}
		}
	}

	private void pullItems(ServerWorld world) {
		Vec3d center = new Vec3d(getX(), getBodyY(0.5), getZ());
		Box box = Box.of(center, PULL_RADIUS * 2, PULL_RADIUS * 2, PULL_RADIUS * 2);
		for (ItemEntity item : world.getEntitiesByClass(ItemEntity.class, box, e -> e.isAlive())) {
			Vec3d d = center.subtract(item.getEntityPos());
			double dist = d.length();
			if (dist < 0.6) {
				world.spawnParticles(ModParticles.VOID_PARTICLE, item.getX(), item.getY(), item.getZ(), 4, 0.1, 0.1, 0.1, 0.05);
				item.discard();
			} else if (dist < PULL_RADIUS) {
				double strength = 0.03 * (1.0 - dist / PULL_RADIUS) + 0.01;
				item.addVelocity(d.multiply(strength / dist));
			}
		}
	}

	@Override
	public boolean isInvulnerableTo(ServerWorld world, DamageSource source) {
		if (source.isIn(DamageTypeTags.IS_FALL) || source.isIn(DamageTypeTags.IS_DROWNING) || source.isOf(DamageTypes.IN_WALL)
			|| source.isOf(DamageTypes.CRAMMING) || source.isIn(DamageTypeTags.IS_FIRE)) {
			return true;
		}
		return super.isInvulnerableTo(world, source);
	}

	@Override
	public boolean damage(ServerWorld world, DamageSource source, float amount) {
		boolean result = super.damage(world, source, amount);
		if (result && source.getAttacker() instanceof ServerPlayerEntity player) {
			JournalManager.unlock(player, JournalEntry.SMALL_HOLES);
		}
		return result;
	}

	@Override
	public void onDeath(DamageSource source) {
		super.onDeath(source);
		if (this.getEntityWorld() instanceof ServerWorld world) {
			world.spawnParticles(ModParticles.COSMIC_FLASH, getX(), getBodyY(0.5), getZ(), 1, 0, 0, 0, 0);
			world.spawnParticles(ModParticles.WHITE_SPARK, getX(), getBodyY(0.5), getZ(), 24, 0.4, 0.4, 0.4, 0.2);
			if (source.getAttacker() instanceof ServerPlayerEntity player) {
				JournalManager.unlock(player, JournalEntry.SHARDS);
			}
		}
	}

	@Override
	public boolean handleFallDamage(double fallDistance, float damagePerDistance, DamageSource damageSource) {
		return false;
	}

	@Override
	public boolean canBreatheInWater() {
		return true;
	}

	@Override
	public boolean isPushable() {
		return false;
	}

	@Override
	public boolean isPushedByFluids() {
		return false;
	}

	@Override
	public void takeKnockback(double strength, double x, double z) {
		// anchored in space-time
	}

	@Override
	protected SoundEvent getAmbientSound() {
		return ModSounds.SMALL_BLACK_HOLE_AMBIENT;
	}

	@Override
	public int getMinAmbientSoundDelay() {
		return 160;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return ModSounds.SMALL_BLACK_HOLE_HURT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return ModSounds.SMALL_BLACK_HOLE_DEATH;
	}

	@Override
	protected void readCustomData(ReadView view) {
		super.readCustomData(view);
		lifeTicks = view.getInt("teoe_life", 0);
		if (view.getBoolean("teoe_has_anchor", false)) {
			anchor = new Vec3d(view.getDouble("teoe_ax", getX()), view.getDouble("teoe_ay", getY()), view.getDouble("teoe_az", getZ()));
		}
	}

	@Override
	protected void writeCustomData(WriteView view) {
		super.writeCustomData(view);
		view.putInt("teoe_life", lifeTicks);
		if (anchor != null) {
			view.putBoolean("teoe_has_anchor", true);
			view.putDouble("teoe_ax", anchor.x);
			view.putDouble("teoe_ay", anchor.y);
			view.putDouble("teoe_az", anchor.z);
		}
	}

	public int getLifeTicks() {
		return lifeTicks;
	}

	public void setLifeTicks(int ticks) {
		lifeTicks = ticks;
	}
}
