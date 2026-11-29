package com.theendofeverything.entities;

import com.theendofeverything.config.ConfigManager;
import com.theendofeverything.data.EndState;
import com.theendofeverything.data.JournalEntry;
import com.theendofeverything.data.WorldPhase;
import com.theendofeverything.registry.ModItems;
import com.theendofeverything.registry.ModParticles;
import com.theendofeverything.sounds.ModSounds;
import com.theendofeverything.whitehole.WhiteHoleGrowth;
import com.theendofeverything.world.CatastropheManager;
import com.theendofeverything.world.CorruptionManager;
import com.theendofeverything.world.JournalManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityDimensions;
import net.minecraft.entity.EntityPose;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.MovementType;
import net.minecraft.entity.attribute.DefaultAttributeContainer;
import net.minecraft.entity.attribute.EntityAttributeInstance;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.data.TrackedDataHandlerRegistry;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.Monster;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.tag.DamageTypeTags;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.storage.ReadView;
import net.minecraft.storage.WriteView;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.TeleportTarget;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * The White Hole: summoned from a White Hole Core, tamed with shards, grows through six stages
 * by absorbing dropped items and being fed, and at stage VI can absorb the main black hole.
 *
 * <p>Behaviour modes: {@link #MODE_FOLLOW} (normal; also covers sitting/untamed),
 * {@link #MODE_COLLISION} (flying to the black hole) and {@link #MODE_ABSORBING} (draining it).
 * Stage abilities (cumulative, tamed only): I magnet items to owner, II eject absorbed items,
 * III regenerate the owner, IV repel hostile mobs, V cleanse corruption, VI absorb the black hole.</p>
 */
public class WhiteHoleEntity extends MobEntity {
	public static final int MODE_FOLLOW = 0;
	public static final int MODE_COLLISION = 1;
	public static final int MODE_ABSORBING = 2;
	private static final int MAX_STORED_STACKS = 32;

	private static final TrackedData<Integer> STAGE = DataTracker.registerData(WhiteHoleEntity.class, TrackedDataHandlerRegistry.INTEGER);
	private static final TrackedData<Boolean> TAMED = DataTracker.registerData(WhiteHoleEntity.class, TrackedDataHandlerRegistry.BOOLEAN);
	private static final TrackedData<Boolean> SITTING = DataTracker.registerData(WhiteHoleEntity.class, TrackedDataHandlerRegistry.BOOLEAN);
	private static final TrackedData<Integer> MODE = DataTracker.registerData(WhiteHoleEntity.class, TrackedDataHandlerRegistry.INTEGER);
	private static final TrackedData<Float> PROGRESS = DataTracker.registerData(WhiteHoleEntity.class, TrackedDataHandlerRegistry.FLOAT);

	private final WhiteHoleGrowth growth = new WhiteHoleGrowth();
	private final List<ItemStack> absorbed = new ArrayList<>();
	private UUID ownerUuid;
	private Vec3d home;
	private int ownerMissingTicks;

	public WhiteHoleEntity(EntityType<? extends WhiteHoleEntity> type, World world) {
		super(type, world);
		this.setNoGravity(true);
		this.noClip = true;
		this.setPersistent();
	}

	public static DefaultAttributeContainer.Builder createAttributes() {
		return MobEntity.createMobAttributes()
			.add(EntityAttributes.MAX_HEALTH, WhiteHoleGrowth.maxHealthForStage(1))
			.add(EntityAttributes.MOVEMENT_SPEED, 0.3)
			.add(EntityAttributes.FLYING_SPEED, 0.6)
			.add(EntityAttributes.ATTACK_DAMAGE, 4.0)
			.add(EntityAttributes.KNOCKBACK_RESISTANCE, 1.0)
			.add(EntityAttributes.FOLLOW_RANGE, 48.0);
	}

	@Override
	protected void initDataTracker(DataTracker.Builder builder) {
		super.initDataTracker(builder);
		builder.add(STAGE, 1);
		builder.add(TAMED, false);
		builder.add(SITTING, false);
		builder.add(MODE, MODE_FOLLOW);
		builder.add(PROGRESS, 0f);
	}

	// ------------------------------------------------------------------ accessors
	public int getStage() {
		return this.dataTracker.get(STAGE);
	}

	public boolean isTamed() {
		return this.dataTracker.get(TAMED);
	}

	public boolean isSitting() {
		return this.dataTracker.get(SITTING);
	}

	public int getMode() {
		return this.dataTracker.get(MODE);
	}

	public float getStageProgress() {
		return this.dataTracker.get(PROGRESS);
	}

	public UUID getOwnerUuid() {
		return ownerUuid;
	}

	public WhiteHoleGrowth getGrowth() {
		return growth;
	}

	public boolean isOwner(PlayerEntity player) {
		return ownerUuid != null && ownerUuid.equals(player.getUuid());
	}

	public void setOwner(UUID owner) {
		this.ownerUuid = owner;
		this.dataTracker.set(TAMED, owner != null);
	}

	public void setMode(int mode) {
		this.dataTracker.set(MODE, mode);
	}

	public void setSitting(boolean sitting) {
		this.dataTracker.set(SITTING, sitting);
	}

	public float getVisualScale() {
		return WhiteHoleGrowth.scaleForStage(getStage());
	}

	/** Admin/command override of the stage. */
	public void setStageDirect(int stage) {
		growth.setStage(stage);
		applyStage(false);
	}

	/** Called by the catastrophe manager after the black hole has been absorbed. */
	public void onRebirth() {
		growth.resetAfterRebirth();
		setMode(MODE_FOLLOW);
		setSitting(false);
		applyStage(false);
		this.setHealth(this.getMaxHealth());
	}

	// ------------------------------------------------------------------ size
	@Override
	protected EntityDimensions getBaseDimensions(EntityPose pose) {
		float s = WhiteHoleGrowth.scaleForStage(getStage());
		return EntityDimensions.fixed(s, s);
	}

	@Override
	public void onTrackedDataSet(TrackedData<?> data) {
		super.onTrackedDataSet(data);
		if (STAGE.equals(data)) {
			this.calculateDimensions();
		}
	}

	private void applyStage(boolean announce) {
		int stage = growth.stage();
		int before = this.dataTracker.get(STAGE);
		this.dataTracker.set(STAGE, stage);
		this.dataTracker.set(PROGRESS, growth.progress());
		EntityAttributeInstance health = this.getAttributeInstance(EntityAttributes.MAX_HEALTH);
		if (health != null) {
			health.setBaseValue(WhiteHoleGrowth.maxHealthForStage(stage));
		}
		EntityAttributeInstance attack = this.getAttributeInstance(EntityAttributes.ATTACK_DAMAGE);
		if (attack != null) {
			attack.setBaseValue(4.0 + 2.0 * (stage - 1));
		}
		if (this.getHealth() > this.getMaxHealth()) {
			this.setHealth(this.getMaxHealth());
		}
		this.calculateDimensions();
		if (announce && stage > before && this.getEntityWorld() instanceof ServerWorld world) {
			world.playSound(null, getX(), getY(), getZ(), ModSounds.WHITE_HOLE_EVOLVE, SoundCategory.NEUTRAL, 2.0f, 1.0f);
			world.spawnParticles(ModParticles.WHITE_SPARK, getX(), getBodyY(0.5), getZ(), 60, 0.8, 0.8, 0.8, 0.25);
			world.spawnParticles(ModParticles.COSMIC_FLASH, getX(), getBodyY(0.5), getZ(), 1, 0, 0, 0, 0);
			this.setHealth(this.getMaxHealth());
			ServerPlayerEntity owner = getOwnerPlayer(world);
			if (owner != null) {
				owner.sendMessage(Text.translatable("message.the_end_of_everything.white_hole.evolved", roman(stage)).formatted(Formatting.AQUA), false);
				for (int s = 1; s <= stage; s++) {
					JournalManager.unlock(owner, JournalEntry.forWhiteHoleStage(s));
				}
			}
		}
	}

	public static String roman(int stage) {
		return switch (stage) {
			case 1 -> "I";
			case 2 -> "II";
			case 3 -> "III";
			case 4 -> "IV";
			case 5 -> "V";
			default -> "VI";
		};
	}

	private void addEnergy(int amount) {
		growth.addEnergy(amount);
		applyStage(true);
	}

	// ------------------------------------------------------------------ interaction
	@Override
	protected ActionResult interactMob(PlayerEntity player, Hand hand) {
		ItemStack stack = player.getStackInHand(hand);
		if (!(this.getEntityWorld() instanceof ServerWorld world)) {
			return stack.isOf(ModItems.WHITE_HOLE_SHARD) || stack.isOf(ModItems.VOID_ESSENCE) || isTamed() ? ActionResult.SUCCESS : ActionResult.PASS;
		}
		if (!isTamed()) {
			if (!stack.isOf(ModItems.WHITE_HOLE_SHARD)) {
				return ActionResult.PASS;
			}
			stack.decrementUnlessCreative(1, player);
			if (this.random.nextDouble() < ConfigManager.get().tameChance) {
				setOwner(player.getUuid());
				setSitting(false);
				home = null;
				world.playSound(null, getX(), getY(), getZ(), ModSounds.WHITE_HOLE_TAME, SoundCategory.NEUTRAL, 1.5f, 1.0f);
				world.spawnParticles(ModParticles.WHITE_SPARK, getX(), getBodyY(0.6), getZ(), 40, 0.6, 0.6, 0.6, 0.3);
				world.spawnParticles(ParticleTypes.HEART, getX(), getBodyY(1.0), getZ(), 7, 0.5, 0.5, 0.5, 0.1);
				player.sendMessage(Text.translatable("message.the_end_of_everything.white_hole.tamed").formatted(Formatting.AQUA), false);
				if (player instanceof ServerPlayerEntity sp) {
					JournalManager.unlock(sp, JournalEntry.WHITE_HOLE);
					JournalManager.unlock(sp, JournalEntry.WHITE_HOLE_STAGE_1);
				}
			} else {
				world.spawnParticles(ParticleTypes.SMOKE, getX(), getBodyY(0.6), getZ(), 12, 0.4, 0.4, 0.4, 0.02);
				player.sendMessage(Text.translatable("message.the_end_of_everything.white_hole.tame_failed").formatted(Formatting.GRAY), true);
			}
			return ActionResult.SUCCESS;
		}
		if (!isOwner(player)) {
			player.sendMessage(Text.translatable("message.the_end_of_everything.white_hole.not_owner").formatted(Formatting.GRAY), true);
			return ActionResult.FAIL;
		}
		if (stack.isOf(ModItems.WHITE_HOLE_SHARD) || stack.isOf(ModItems.VOID_ESSENCE)) {
			int energy = stack.isOf(ModItems.WHITE_HOLE_SHARD) ? WhiteHoleGrowth.ENERGY_PER_SHARD : WhiteHoleGrowth.ENERGY_PER_VOID_ESSENCE;
			stack.decrementUnlessCreative(1, player);
			world.spawnParticles(ModParticles.WHITE_SPARK, getX(), getBodyY(0.6), getZ(), 16, 0.4, 0.4, 0.4, 0.15);
			addEnergy(energy);
			sendStatus(player);
			return ActionResult.SUCCESS;
		}
		if (player.isSneaking()) {
			setSitting(!isSitting());
			home = isSitting() ? getEntityPos() : null;
			player.sendMessage(Text.translatable(isSitting() ? "message.the_end_of_everything.white_hole.stay" : "message.the_end_of_everything.white_hole.follow")
				.formatted(Formatting.AQUA), true);
			return ActionResult.SUCCESS;
		}
		sendStatus(player);
		return ActionResult.SUCCESS;
	}

	private void sendStatus(PlayerEntity player) {
		int pct = Math.round(growth.progress() * 100);
		player.sendMessage(Text.translatable("message.the_end_of_everything.white_hole.status", roman(growth.stage()), growth.energy(), pct)
			.formatted(Formatting.AQUA), true);
	}

	// ------------------------------------------------------------------ ticking
	@Override
	public void tick() {
		super.tick();
		if (!(this.getEntityWorld() instanceof ServerWorld world) || !this.isAlive()) {
			return;
		}
		if (this.age % 20 == 0 && this.getHealth() < this.getMaxHealth()) {
			this.heal(1.0f);
		}
		if (this.age % 6 == 0) {
			int count = 1 + getStage() / 2;
			world.spawnParticles(ModParticles.WHITE_SPARK, getX(), getBodyY(0.5), getZ(), count, getWidth() * 0.6, getHeight() * 0.6, getWidth() * 0.6, 0.02);
		}
		if (this.age % 140 == 0) {
			world.playSound(null, getX(), getY(), getZ(), ModSounds.WHITE_HOLE_AMBIENT, SoundCategory.NEUTRAL, 0.8f + getStage() * 0.15f, 1.0f);
		}

		int mode = getMode();
		if (mode != MODE_FOLLOW) {
			if (!CatastropheManager.tickCollidingWhiteHole(world, this)) {
				setMode(MODE_FOLLOW);
			}
			return;
		}
		if (isTamed() && growth.isMaxStage() && this.age % 20 == 0 && CatastropheManager.tryBeginCollision(world, this)) {
			setMode(MODE_COLLISION);
			setSitting(false);
			return;
		}

		ServerPlayerEntity owner = isTamed() ? getOwnerPlayer(world) : null;
		if (!isTamed()) {
			idle(world);
			absorbItems(world);
		} else if (isSitting()) {
			hold();
			absorbItems(world);
		} else {
			follow(world, owner);
		}
		if (isTamed() && owner != null && owner.getEntityWorld() == world && owner.squaredDistanceTo(this) < 16 * 16) {
			useAbilities(world, owner);
		}
	}

	@Override
	public void travel(Vec3d movementInput) {
		this.move(MovementType.SELF, this.getVelocity());
		this.setVelocity(this.getVelocity().multiply(0.82));
	}

	private void idle(ServerWorld world) {
		if (home == null) {
			home = getEntityPos();
		}
		double t = this.age * 0.02;
		Vec3d target = home.add(Math.cos(t) * 1.5, Math.sin(this.age * 0.05) * 0.4, Math.sin(t) * 1.5);
		steerTowards(target, 0.05);
	}

	private void hold() {
		if (home == null) {
			home = getEntityPos();
		}
		steerTowards(home.add(0, Math.sin(this.age * 0.06) * 0.3, 0), 0.08);
	}

	private void follow(ServerWorld world, ServerPlayerEntity owner) {
		if (owner == null) {
			ServerPlayerEntity elsewhere = ownerUuid == null ? null : world.getServer().getPlayerManager().getPlayer(ownerUuid);
			if (elsewhere != null && elsewhere.getEntityWorld() != world && !elsewhere.isSpectator()) {
				// Owner changed dimension: follow after a short delay.
				if (++ownerMissingTicks > 60) {
					ownerMissingTicks = 0;
					Vec3d dest = elsewhere.getEntityPos().add(0, 2.5, 0);
					this.teleportTo(new TeleportTarget(elsewhere.getEntityWorld(), dest, Vec3d.ZERO, getYaw(), getPitch(), TeleportTarget.NO_OP));
				}
			} else {
				hold();
			}
			return;
		}
		ownerMissingTicks = 0;
		double dist = this.distanceTo(owner);
		if (dist > 32) {
			Vec3d behind = owner.getRotationVector().multiply(-2.5).add(owner.getEntityPos()).add(0, 2.2, 0);
			this.requestTeleport(behind.x, behind.y, behind.z);
			this.setVelocity(Vec3d.ZERO);
			return;
		}
		Vec3d look = owner.getRotationVector();
		Vec3d side = new Vec3d(-look.z, 0, look.x).normalize();
		double orbit = Math.sin(this.age * 0.03) * 1.2;
		Vec3d target = owner.getEntityPos().add(look.x * -3.0 + side.x * orbit, 2.0 + Math.sin(this.age * 0.08) * 0.3, look.z * -3.0 + side.z * orbit);
		double keep = Math.max(0, dist - 3.0);
		steerTowards(target, keep > 2 ? 0.14 : 0.06);
		this.getLookControl().lookAt(owner, 10f, 10f);
	}

	/** Smooth acceleration towards a point. */
	public void steerTowards(Vec3d target, double accel) {
		Vec3d delta = target.subtract(getEntityPos());
		double len = delta.length();
		if (len < 0.05) {
			return;
		}
		Vec3d push = delta.multiply(Math.min(1.0, len) * accel / len);
		this.setVelocity(this.getVelocity().add(push));
	}

	private void absorbItems(ServerWorld world) {
		if (this.age % 2 != 0) {
			return;
		}
		double radius = 3.0 + getStage() * 0.75;
		Vec3d center = new Vec3d(getX(), getBodyY(0.5), getZ());
		for (ItemEntity item : world.getEntitiesByClass(ItemEntity.class, Box.of(center, radius * 2, radius * 2, radius * 2), ItemEntity::isAlive)) {
			Vec3d d = center.subtract(item.getEntityPos());
			double dist = d.length();
			if (dist < 0.9 + getWidth() * 0.4) {
				ItemStack stack = item.getStack();
				int per = stack.isOf(ModItems.WHITE_HOLE_SHARD) ? WhiteHoleGrowth.ENERGY_PER_SHARD
					: stack.isOf(ModItems.VOID_ESSENCE) ? WhiteHoleGrowth.ENERGY_PER_VOID_ESSENCE : WhiteHoleGrowth.ENERGY_PER_ITEM;
				int energy = per * stack.getCount();
				if (absorbed.size() < MAX_STORED_STACKS && per == WhiteHoleGrowth.ENERGY_PER_ITEM) {
					absorbed.add(stack.copy());
				}
				item.discard();
				world.spawnParticles(ModParticles.WHITE_SPARK, item.getX(), item.getY(), item.getZ(), 6, 0.1, 0.1, 0.1, 0.1);
				addEnergy(energy);
			} else if (dist > 0) {
				item.addVelocity(d.multiply(0.06 / dist));
			}
		}
	}

	private void useAbilities(ServerWorld world, ServerPlayerEntity owner) {
		int stage = getStage();
		// I: magnet – nearby dropped items fly to the owner while following.
		if (!isSitting() && this.age % 2 == 0) {
			Vec3d ownerPos = owner.getEntityPos().add(0, 0.5, 0);
			for (ItemEntity item : world.getEntitiesByClass(ItemEntity.class, this.getBoundingBox().expand(8.0), ItemEntity::isAlive)) {
				Vec3d d = ownerPos.subtract(item.getEntityPos());
				double dist = d.length();
				if (dist > 0.5) {
					item.addVelocity(d.multiply(0.08 / dist));
				}
			}
		}
		// II: eject absorbed items (sometimes transmuted into something useful).
		if (stage >= 2 && this.age % 300 == 0 && !absorbed.isEmpty()) {
			ItemStack out = absorbed.remove(absorbed.size() - 1);
			if (this.random.nextFloat() < 0.2f) {
				out = transmute(out);
			}
			ItemEntity drop = new ItemEntity(world, getX(), getBodyY(0.5), getZ(), out);
			double angle = this.random.nextDouble() * Math.PI * 2;
			drop.setVelocity(Math.cos(angle) * 0.35, 0.3, Math.sin(angle) * 0.35);
			drop.setPickupDelay(20);
			world.spawnEntity(drop);
			world.playSound(null, getX(), getY(), getZ(), ModSounds.WHITE_HOLE_EJECT, SoundCategory.NEUTRAL, 1.0f, 1.0f);
		}
		// III: regenerate the owner.
		if (stage >= 3 && this.age % 40 == 0 && owner.squaredDistanceTo(this) < 8 * 8 && owner.getHealth() < owner.getMaxHealth()) {
			owner.addStatusEffect(new StatusEffectInstance(StatusEffects.REGENERATION, 80, stage >= 5 ? 1 : 0, true, true));
		}
		// IV: repel hostile mobs.
		if (stage >= 4 && this.age % 10 == 0) {
			Box box = owner.getBoundingBox().expand(8.0);
			for (MobEntity mob : world.getEntitiesByClass(MobEntity.class, box, m -> m instanceof Monster && m.isAlive())) {
				Vec3d away = mob.getEntityPos().subtract(owner.getEntityPos());
				double len = Math.max(0.5, away.horizontalLength());
				mob.addVelocity(away.x / len * 0.9, 0.25, away.z / len * 0.9);
				mob.knockedBack = true;
				world.spawnParticles(ModParticles.WHITE_SPARK, mob.getX(), mob.getBodyY(0.5), mob.getZ(), 3, 0.2, 0.2, 0.2, 0.05);
			}
		}
		// V: cleanse world corruption.
		if (stage >= 5 && this.age % 10 == 0) {
			CorruptionManager.cleanse(world, this.getBlockPos(), 12, 8);
		}
	}

	private ItemStack transmute(ItemStack junk) {
		int count = Math.max(1, junk.getCount() / 4);
		return switch (this.random.nextInt(5)) {
			case 0 -> new ItemStack(Items.IRON_NUGGET, Math.min(64, count * 3));
			case 1 -> new ItemStack(Items.GOLD_NUGGET, Math.min(64, count * 2));
			case 2 -> new ItemStack(Items.EXPERIENCE_BOTTLE, Math.min(16, count));
			case 3 -> new ItemStack(Items.AMETHYST_SHARD, Math.min(64, count));
			default -> new ItemStack(Items.GLOWSTONE_DUST, Math.min(64, count * 2));
		};
	}

	public ServerPlayerEntity getOwnerPlayer(ServerWorld world) {
		if (ownerUuid == null) {
			return null;
		}
		PlayerEntity player = world.getPlayerByUuid(ownerUuid);
		return player instanceof ServerPlayerEntity sp ? sp : null;
	}

	// ------------------------------------------------------------------ damage
	@Override
	public boolean isInvulnerableTo(ServerWorld world, DamageSource source) {
		if (source.isIn(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
			return false;
		}
		if (getMode() != MODE_FOLLOW) {
			return true;
		}
		if (source.isIn(DamageTypeTags.IS_FALL) || source.isIn(DamageTypeTags.IS_DROWNING) || source.isIn(DamageTypeTags.IS_FIRE)
			|| source.isIn(DamageTypeTags.IS_EXPLOSION) || source.getAttacker() == null) {
			return true;
		}
		if (isTamed()) {
			Entity attacker = source.getAttacker();
			if (!(attacker instanceof PlayerEntity player) || isOwner(player)) {
				return true;
			}
		}
		return super.isInvulnerableTo(world, source);
	}

	@Override
	public boolean handleFallDamage(double fallDistance, float damagePerDistance, DamageSource damageSource) {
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
	public void takeKnockback(double strength, double x, double z) {
	}

	@Override
	public boolean canBreatheInWater() {
		return true;
	}

	@Override
	public boolean cannotDespawn() {
		return true;
	}

	@Override
	public boolean canImmediatelyDespawn(double distanceSquared) {
		return false;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return ModSounds.WHITE_HOLE_EJECT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return ModSounds.SMALL_BLACK_HOLE_DEATH;
	}

	// ------------------------------------------------------------------ persistence
	@Override
	protected void writeCustomData(WriteView view) {
		super.writeCustomData(view);
		if (ownerUuid != null) {
			view.putString("teoe_owner", ownerUuid.toString());
		}
		view.putInt("teoe_energy", growth.energy());
		view.putInt("teoe_stage", growth.stage());
		view.putBoolean("teoe_sitting", isSitting());
		view.putInt("teoe_mode", getMode());
		if (home != null) {
			view.putBoolean("teoe_has_home", true);
			view.putDouble("teoe_hx", home.x);
			view.putDouble("teoe_hy", home.y);
			view.putDouble("teoe_hz", home.z);
		}
		WriteView.ListAppender<ItemStack> list = view.getListAppender("teoe_absorbed", ItemStack.CODEC);
		for (ItemStack stack : absorbed) {
			if (!stack.isEmpty()) {
				list.add(stack);
			}
		}
	}

	@Override
	protected void readCustomData(ReadView view) {
		super.readCustomData(view);
		String owner = view.getString("teoe_owner", "");
		UUID parsed = null;
		if (!owner.isEmpty()) {
			try {
				parsed = UUID.fromString(owner);
			} catch (IllegalArgumentException ignored) {
				parsed = null;
			}
		}
		setOwner(parsed);
		WhiteHoleGrowth loaded = new WhiteHoleGrowth(view.getInt("teoe_energy", 0), view.getInt("teoe_stage", 1));
		growth.setStage(loaded.stage());
		growth.addEnergy(loaded.energy() - growth.energy());
		setSitting(view.getBoolean("teoe_sitting", false));
		setMode(view.getInt("teoe_mode", MODE_FOLLOW));
		if (view.getBoolean("teoe_has_home", false)) {
			home = new Vec3d(view.getDouble("teoe_hx", getX()), view.getDouble("teoe_hy", getY()), view.getDouble("teoe_hz", getZ()));
		}
		absorbed.clear();
		for (ItemStack stack : view.getTypedListView("teoe_absorbed", ItemStack.CODEC)) {
			if (absorbed.size() < MAX_STORED_STACKS) {
				absorbed.add(stack);
			}
		}
		applyStage(false);
	}

	/** Phase sanity: called when the world state says no collision is happening. */
	public void validateMode(EndState state) {
		if (getMode() != MODE_FOLLOW && (state.collidingWhiteHole() == null || !state.collidingWhiteHole().equals(getUuid())
			|| !(state.phase() == WorldPhase.COLLISION || state.phase() == WorldPhase.ABSORBING))) {
			setMode(MODE_FOLLOW);
		}
	}

	public static float lerpAngle(float delta, float from, float to) {
		return MathHelper.lerpAngleDegrees(delta, from, to);
	}
}
