package com.theendofeverything.entities;

import com.theendofeverything.effects.ModDamageTypes;
import com.theendofeverything.items.AmmoCategory;
import com.theendofeverything.registry.ModEntities;
import com.theendofeverything.registry.ModItems;
import com.theendofeverything.registry.ModParticles;
import com.theendofeverything.world.CatastropheManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.projectile.thrown.ThrownItemEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.storage.ReadView;
import net.minecraft.storage.WriteView;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/**
 * White Hole Bow projectile: carries a copy of ANY item (synced through the thrown-item tracked
 * stack) and is rendered as that item spinning inside an energy billboard.
 *
 * <p>Each server tick the swept segment (previous position to current position) is tested against
 * the main black hole's event-horizon sphere; an intersection is a <em>confirmed hit</em> that
 * removes exactly 1 HP (see {@link CatastropheManager#onProjectileTick}). Being pulled by gravity
 * alone never causes damage because the gravity system never consumes these projectiles.</p>
 */
public class EnergyProjectileEntity extends ThrownItemEntity {
	private static final int MAX_LIFE = 200;
	private float damageMultiplier = 1.0f;
	private boolean returnsItem = true;
	private boolean spent;

	public EnergyProjectileEntity(EntityType<? extends EnergyProjectileEntity> type, World world) {
		super(type, world);
	}

	public EnergyProjectileEntity(World world, LivingEntity owner, ItemStack ammo) {
		super(ModEntities.ENERGY_PROJECTILE, owner, world, ammo);
	}

	public void setDamageMultiplier(float multiplier) {
		this.damageMultiplier = multiplier;
	}

	public void setReturnsItem(boolean returnsItem) {
		this.returnsItem = returnsItem;
	}

	public AmmoCategory getCategory() {
		return AmmoCategory.of(this.getStack());
	}

	public boolean isSpent() {
		return spent;
	}

	public void markSpent() {
		spent = true;
	}

	@Override
	protected Item getDefaultItem() {
		return ModItems.VOID_ESSENCE;
	}

	@Override
	protected double getGravity() {
		return getCategory().gravity();
	}

	@Override
	public void tick() {
		Vec3d before = this.getEntityPos();
		super.tick();
		World world = this.getEntityWorld();
		if (world.isClient()) {
			int color = getCategory().color();
			for (int i = 0; i < 2; i++) {
				double t = i * 0.5;
				world.addParticleClient(ModParticles.ENERGY_TRAIL,
					before.x + (getX() - before.x) * t, before.y + (getY() - before.y) * t, before.z + (getZ() - before.z) * t,
					((color >> 16) & 255) / 255.0, ((color >> 8) & 255) / 255.0, (color & 255) / 255.0);
			}
			return;
		}
		if (this.isRemoved() || spent) {
			return;
		}
		if (this.age > MAX_LIFE) {
			this.discard();
			return;
		}
		CatastropheManager.onProjectileTick((ServerWorld) world, this, before, this.getEntityPos());
	}

	public float computeDamage() {
		return AmmoCategory.baseDamage(this.getStack()) * damageMultiplier;
	}

	@Override
	protected boolean canHit(Entity entity) {
		return !(entity instanceof BlackHoleEntity) && !(entity instanceof EnergyProjectileEntity) && super.canHit(entity);
	}

	@Override
	protected void onEntityHit(EntityHitResult hit) {
		super.onEntityHit(hit);
		if (!(this.getEntityWorld() instanceof ServerWorld world) || spent) {
			return;
		}
		Entity target = hit.getEntity();
		target.damage(world, ModDamageTypes.energyProjectile(world, this, this.getOwner()), computeDamage());
		world.spawnParticles(ModParticles.COSMIC_FLASH, getX(), getY(), getZ(), 1, 0, 0, 0, 0);
		world.spawnParticles(ModParticles.ENERGY_TRAIL, getX(), getY(), getZ(), 10, 0.2, 0.2, 0.2, 0.1);
		spent = true;
		this.discard();
	}

	@Override
	protected void onBlockHit(BlockHitResult hit) {
		super.onBlockHit(hit);
		if (!(this.getEntityWorld() instanceof ServerWorld world) || spent) {
			return;
		}
		world.spawnParticles(ParticleTypes.END_ROD, getX(), getY(), getZ(), 8, 0.15, 0.15, 0.15, 0.08);
		world.spawnParticles(ModParticles.ENERGY_TRAIL, getX(), getY(), getZ(), 6, 0.2, 0.2, 0.2, 0.05);
		if (returnsItem && !this.getStack().isEmpty()) {
			Vec3d back = this.getVelocity().normalize().multiply(-0.3);
			ItemEntity drop = new ItemEntity(world, getX() + back.x, getY() + back.y, getZ() + back.z, this.getStack().copy());
			drop.setToDefaultPickupDelay();
			world.spawnEntity(drop);
		}
		spent = true;
		this.discard();
	}

	@Override
	protected void writeCustomData(WriteView view) {
		super.writeCustomData(view);
		view.putFloat("teoe_damage_mult", damageMultiplier);
		view.putBoolean("teoe_returns", returnsItem);
	}

	@Override
	protected void readCustomData(ReadView view) {
		super.readCustomData(view);
		damageMultiplier = view.getFloat("teoe_damage_mult", 1.0f);
		returnsItem = view.getBoolean("teoe_returns", true);
	}
}
