package com.theendofeverything.entities;

import com.theendofeverything.blackhole.BlackHoleStage;
import com.theendofeverything.data.EndState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityDimensions;
import net.minecraft.entity.EntityPose;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.data.TrackedDataHandlerRegistry;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.storage.ReadView;
import net.minecraft.storage.WriteView;
import net.minecraft.world.World;

/**
 * The single main black hole. This entity is only an anchor/visual: all gameplay logic lives in
 * {@link com.theendofeverything.blackhole.BlackHoleManager}, which works from {@link EndState}
 * so the catastrophe keeps running (and the entity is recreated) even if the entity is unloaded.
 *
 * <p>It cannot be damaged by normal means; HP lives in the persistent state and only decreases
 * through confirmed White Hole Bow hits or white hole absorption.</p>
 */
public class BlackHoleEntity extends Entity {
	private static final TrackedData<Integer> STAGE = DataTracker.registerData(BlackHoleEntity.class, TrackedDataHandlerRegistry.INTEGER);
	private static final TrackedData<Float> RADIUS = DataTracker.registerData(BlackHoleEntity.class, TrackedDataHandlerRegistry.FLOAT);

	public BlackHoleEntity(EntityType<? extends BlackHoleEntity> type, World world) {
		super(type, world);
		this.noClip = true;
		this.setNoGravity(true);
	}

	@Override
	protected void initDataTracker(DataTracker.Builder builder) {
		builder.add(STAGE, 1);
		builder.add(RADIUS, 3.0f);
	}

	public BlackHoleStage getStage() {
		return BlackHoleStage.fromLevel(this.dataTracker.get(STAGE));
	}

	public void setStage(BlackHoleStage stage, float radius) {
		this.dataTracker.set(STAGE, stage.level());
		this.dataTracker.set(RADIUS, radius);
	}

	public float getRadius() {
		return this.dataTracker.get(RADIUS);
	}

	@Override
	public void tick() {
		super.tick();
		this.setVelocity(0, 0, 0);
		if (this.getEntityWorld() instanceof ServerWorld serverWorld && this.age % 40 == 0) {
			EndState state = EndState.get(serverWorld.getServer());
			// Stale duplicates (e.g. an old copy saved in a region file) are removed.
			if (!state.phase().hasBlackHole() || state.blackHoleUuid() == null || !state.blackHoleUuid().equals(this.getUuid())
				|| serverWorld != serverWorld.getServer().getOverworld()) {
				this.discard();
			}
		}
	}

	@Override
	public EntityDimensions getDimensions(EntityPose pose) {
		return EntityDimensions.fixed(1.0f, 1.0f);
	}

	@Override
	public boolean damage(ServerWorld world, DamageSource source, float amount) {
		return false;
	}

	@Override
	public boolean isInvulnerable() {
		return true;
	}

	@Override
	public boolean canHit() {
		return false;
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
	public boolean shouldRender(double distance) {
		return true;
	}

	@Override
	public boolean isImmuneToExplosion(net.minecraft.world.explosion.Explosion explosion) {
		return true;
	}

	@Override
	protected void readCustomData(ReadView view) {
		this.dataTracker.set(STAGE, view.getInt("stage", 1));
		this.dataTracker.set(RADIUS, view.getFloat("radius", 3.0f));
	}

	@Override
	protected void writeCustomData(WriteView view) {
		view.putInt("stage", this.dataTracker.get(STAGE));
		view.putFloat("radius", this.dataTracker.get(RADIUS));
	}
}
