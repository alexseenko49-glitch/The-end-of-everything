package com.theendofeverything.entities;

import com.theendofeverything.config.ConfigManager;
import com.theendofeverything.registry.ModBlocks;
import com.theendofeverything.registry.ModEntities;
import com.theendofeverything.registry.ModItems;
import com.theendofeverything.registry.ModParticles;
import com.theendofeverything.sounds.ModSounds;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.data.TrackedDataHandlerRegistry;
import net.minecraft.entity.projectile.thrown.ThrownItemEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.storage.ReadView;
import net.minecraft.storage.WriteView;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * Falling cosmic debris used by cosmic events: a <em>meteor</em> (void fragment that explodes
 * weakly and leaves void stone) or a <em>star</em> (lands gently and leaves White Hole Shards —
 * a fair extra source of shards).
 */
public class CosmicFragmentEntity extends ThrownItemEntity {
	private static final TrackedData<Boolean> STAR = DataTracker.registerData(CosmicFragmentEntity.class, TrackedDataHandlerRegistry.BOOLEAN);

	public CosmicFragmentEntity(EntityType<? extends CosmicFragmentEntity> type, World world) {
		super(type, world);
	}

	public static CosmicFragmentEntity create(World world, double x, double y, double z, boolean star) {
		CosmicFragmentEntity entity = new CosmicFragmentEntity(ModEntities.COSMIC_FRAGMENT, world);
		entity.setPosition(x, y, z);
		entity.setStar(star);
		entity.setItem(new ItemStack(star ? ModItems.WHITE_HOLE_SHARD : ModBlocks.VOID_STONE.asItem()));
		return entity;
	}

	@Override
	protected void initDataTracker(DataTracker.Builder builder) {
		super.initDataTracker(builder);
		builder.add(STAR, false);
	}

	public boolean isStar() {
		return this.dataTracker.get(STAR);
	}

	public void setStar(boolean star) {
		this.dataTracker.set(STAR, star);
	}

	@Override
	protected Item getDefaultItem() {
		return ModBlocks.VOID_STONE.asItem();
	}

	@Override
	protected double getGravity() {
		return isStar() ? 0.03 : 0.06;
	}

	@Override
	public void tick() {
		super.tick();
		World world = this.getEntityWorld();
		if (world.isClient()) {
			world.addParticleClient(isStar() ? ModParticles.WHITE_SPARK : ModParticles.VOID_PARTICLE, getX(), getY(), getZ(), 0, 0, 0);
			world.addParticleClient(isStar() ? ParticleTypes.END_ROD : ParticleTypes.SMOKE, getX(), getY(), getZ(), 0, 0.02, 0);
		} else if (this.age > 1200 || this.getY() < world.getBottomY() - 16) {
			this.discard();
		}
	}

	@Override
	protected void onCollision(HitResult hit) {
		super.onCollision(hit);
		if (!(this.getEntityWorld() instanceof ServerWorld world) || this.isRemoved()) {
			return;
		}
		if (isStar()) {
			int shards = 1 + this.random.nextInt(2);
			ItemEntity drop = new ItemEntity(world, getX(), getY() + 0.5, getZ(), new ItemStack(ModItems.WHITE_HOLE_SHARD, shards));
			drop.setVelocity(0, 0.2, 0);
			drop.setGlowing(true);
			world.spawnEntity(drop);
			world.spawnParticles(ModParticles.COSMIC_FLASH, getX(), getY() + 0.5, getZ(), 1, 0, 0, 0, 0);
			world.spawnParticles(ModParticles.WHITE_SPARK, getX(), getY() + 0.5, getZ(), 40, 0.5, 0.5, 0.5, 0.3);
			world.playSound(null, getX(), getY(), getZ(), ModSounds.COSMIC_EVENT, SoundCategory.AMBIENT, 2.0f, 1.6f);
		} else {
			boolean grief = ConfigManager.get().griefingEnabled;
			world.createExplosion(this, getX(), getY(), getZ(), 1.6f, false, grief ? World.ExplosionSourceType.TNT : World.ExplosionSourceType.NONE);
			if (grief && hit instanceof BlockHitResult blockHit) {
				BlockPos place = blockHit.getBlockPos().offset(blockHit.getSide());
				if (world.getBlockState(place).isAir() && world.getWorldBorder().contains(place)) {
					world.setBlockState(place, ModBlocks.VOID_STONE.getDefaultState());
				}
			}
			world.spawnParticles(ModParticles.VOID_PARTICLE, getX(), getY(), getZ(), 20, 0.6, 0.6, 0.6, 0.1);
		}
		this.discard();
	}

	@Override
	protected void writeCustomData(WriteView view) {
		super.writeCustomData(view);
		view.putBoolean("teoe_star", isStar());
	}

	@Override
	protected void readCustomData(ReadView view) {
		super.readCustomData(view);
		setStar(view.getBoolean("teoe_star", false));
	}
}
