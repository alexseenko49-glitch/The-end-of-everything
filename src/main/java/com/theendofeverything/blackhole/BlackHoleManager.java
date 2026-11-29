package com.theendofeverything.blackhole;

import com.theendofeverything.TheEndOfEverything;
import com.theendofeverything.config.ConfigManager;
import com.theendofeverything.config.ModConfig;
import com.theendofeverything.data.EndState;
import com.theendofeverything.data.JournalEntry;
import com.theendofeverything.data.WorldPhase;
import com.theendofeverything.entities.BlackHoleEntity;
import com.theendofeverything.entities.WhiteHoleEntity;
import com.theendofeverything.networking.CosmicFxPayload;
import com.theendofeverything.networking.ModNetworking;
import com.theendofeverything.registry.ModEntities;
import com.theendofeverything.registry.ModParticles;
import com.theendofeverything.sounds.ModSounds;
import com.theendofeverything.world.CatastropheManager;
import com.theendofeverything.world.CorruptionManager;
import com.theendofeverything.world.JournalManager;
import net.minecraft.block.BlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.boss.BossBar;
import net.minecraft.entity.boss.ServerBossBar;
import net.minecraft.entity.decoration.DisplayEntity;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ChunkTicketType;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.UUID;

/**
 * Server-side driver of the main black hole while the world is ACTIVE / COLLISION / ABSORBING.
 *
 * <p>Responsibilities, all bounded per tick: keep the black hole's chunks loaded with a custom
 * chunk ticket; make sure exactly one {@link BlackHoleEntity} exists (recreating it from
 * {@link EndState} if it vanished); stage progression; gravity ({@link GravityHandler}); block
 * consumption ({@link BlockConsumer}); world corruption ({@link CorruptionManager}); flying debris
 * (block displays, capped); boss bar; white hole absorption drain.</p>
 */
public final class BlackHoleManager {
	/** Custom non-persistent chunk ticket that keeps the black hole (and an approaching white hole) loaded. */
	public static final ChunkTicketType TICKET = Registry.register(Registries.TICKET_TYPE, TheEndOfEverything.id("black_hole"),
		new ChunkTicketType(ChunkTicketType.NO_EXPIRATION, ChunkTicketType.FOR_LOADING | ChunkTicketType.FOR_SIMULATION | ChunkTicketType.RESETS_IDLE_TIMEOUT));
	public static final String DEBRIS_TAG = "teoe_debris";
	private static final int TICKET_RADIUS = 2;

	private static BlockConsumer consumer;
	private static final List<DisplayEntity.BlockDisplayEntity> DEBRIS = new ArrayList<>();
	private static ServerBossBar bossBar;
	private static ChunkPos ticketPos;
	private static ChunkPos whiteHoleTicketPos;
	private static int missingEntityTicks;
	private static int missingWhiteHoleTicks;
	private static long ticks;
	private static final Random RANDOM = Random.create();

	private BlackHoleManager() {
	}

	public static void init() {
		// static registration of the ticket type happens on class load
	}

	/** Reset transient state (server start/stop). */
	public static void resetTransient() {
		consumer = null;
		DEBRIS.clear();
		if (bossBar != null) {
			bossBar.clearPlayers();
		}
		bossBar = null;
		ticketPos = null;
		whiteHoleTicketPos = null;
		missingEntityTicks = 0;
		missingWhiteHoleTicks = 0;
	}

	public static Vec3d center(EndState state) {
		return state.blackHolePos();
	}

	public static double radius(EndState state) {
		return state.stage().radius(ConfigManager.get().radiusMultiplier);
	}

	// ------------------------------------------------------------------ main tick
	public static void tick(ServerWorld world, EndState state) {
		ticks++;
		ModConfig config = ConfigManager.get();
		Vec3d center = state.blackHolePos();
		BlackHoleStage stage = state.stage();
		WorldPhase phase = state.phase();

		ensureTicket(world, center);
		if (ticks % 20 == 0) {
			ensureEntity(world, state);
			updateBossBar(world, state);
		}

		// Stage progression (frozen while a white hole absorbs it).
		if (phase.blackHoleGrows() && !stage.isFinal()) {
			int next = state.stageTicks() + 1;
			if (next >= config.stageDurationTicks(stage.level())) {
				evolve(world, state, stage.next());
			} else {
				state.setStageTicks(next);
			}
		}
		stage = state.stage();

		GravityHandler.apply(world, center, stage, config.radiusMultiplier, config.pullStrengthMultiplier, ticks);

		double radius = stage.radius(config.radiusMultiplier);
		if (config.griefingEnabled && stage.consumesBlocks() && phase != WorldPhase.ABSORBING) {
			if (consumer == null || consumer.queue().capacity() != config.maxQueueSize) {
				consumer = new BlockConsumer(config.maxQueueSize, stage.coreRadius());
			}
			int budget = config.blocksPerTickForStage(stage.level());
			int removed = consumer.tick(world, center, stage.coreRadius(), radius, budget, RANDOM, (pos, blockState) -> onBlockConsumed(world, center, pos, blockState));
			if (removed > 0 && ticks % 30 == 0) {
				world.playSound(null, center.x, center.y, center.z, ModSounds.BLACK_HOLE_CONSUME, SoundCategory.HOSTILE, 3.0f + stage.level(), 0.7f);
			}
		}
		if (config.corruptionEnabled && stage.corrupts() && phase != WorldPhase.ABSORBING) {
			CorruptionManager.tickRing(world, center, radius, config.corruptionPerTick * (stage.corruptsChunks() ? 2 : 1), RANDOM);
		}
		tickDebris(world, center, stage.coreRadius());
		ambient(world, center, stage);

		if (phase == WorldPhase.COLLISION || phase == WorldPhase.ABSORBING) {
			watchWhiteHole(world, state);
		} else {
			releaseWhiteHoleTicket(world);
		}
		if (phase == WorldPhase.ABSORBING && ticks % config.absorbTicksPerHp == 0) {
			CatastropheManager.damageBlackHole(world.getServer(), 1, CatastropheManager.whiteHoleSaviourName(world, state));
		}
	}

	private static void ambient(ServerWorld world, Vec3d center, BlackHoleStage stage) {
		if (ticks % 2 == 0) {
			double spread = stage.coreRadius() * 1.5;
			world.spawnParticles(ModParticles.VOID_PARTICLE, true, false, center.x, center.y, center.z, 2 + stage.level(), spread, spread, spread, 0.05);
		}
		if (ticks % 10 == 0) {
			double r = stage.coreRadius() * 3;
			world.spawnParticles(ModParticles.GRAVITY_DISTORTION, true, false, center.x, center.y, center.z, stage.level(), r, r * 0.4, r, 0.0);
		}
		if (ticks % 80 == 0) {
			world.playSound(null, center.x, center.y, center.z, ModSounds.BLACK_HOLE_HUM, SoundCategory.HOSTILE, 4.0f + stage.level() * 4.0f, 0.6f + 0.1f * (5 - stage.level()));
		}
	}

	private static void onBlockConsumed(ServerWorld world, Vec3d center, BlockPos pos, BlockState state) {
		ModConfig config = ConfigManager.get();
		if (DEBRIS.size() < config.maxDebris && RANDOM.nextFloat() < 0.06f) {
			DisplayEntity.BlockDisplayEntity debris = new DisplayEntity.BlockDisplayEntity(EntityType.BLOCK_DISPLAY, world);
			debris.setBlockState(state);
			debris.setPosition(pos.getX(), pos.getY(), pos.getZ());
			debris.setTeleportDuration(2);
			debris.addCommandTag(DEBRIS_TAG);
			DEBRIS.add(debris); // tracked before spawning so the orphan cleanup on entity load keeps it
			if (!world.spawnEntity(debris)) {
				DEBRIS.remove(debris);
			}
		} else if (RANDOM.nextFloat() < 0.15f) {
			world.spawnParticles(ModParticles.VOID_PARTICLE, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 2, 0.3, 0.3, 0.3, 0.02);
		}
	}

	private static void tickDebris(ServerWorld world, Vec3d center, double coreRadius) {
		Iterator<DisplayEntity.BlockDisplayEntity> it = DEBRIS.iterator();
		while (it.hasNext()) {
			DisplayEntity.BlockDisplayEntity debris = it.next();
			if (debris.isRemoved()) {
				it.remove();
				continue;
			}
			Vec3d pos = debris.getEntityPos().add(0.5, 0.5, 0.5);
			Vec3d delta = center.subtract(pos);
			double dist = delta.length();
			if (dist <= coreRadius || debris.age > 400) {
				world.spawnParticles(ModParticles.VOID_PARTICLE, pos.x, pos.y, pos.z, 3, 0.2, 0.2, 0.2, 0.05);
				debris.discard();
				it.remove();
				continue;
			}
			double speed = Math.min(2.5, 0.15 + debris.age * 0.02);
			Vec3d step = delta.multiply(Math.min(1.0, speed / dist));
			debris.setPosition(debris.getX() + step.x, debris.getY() + step.y, debris.getZ() + step.z);
		}
	}

	// ------------------------------------------------------------------ stage
	public static void evolve(ServerWorld world, EndState state, BlackHoleStage next) {
		if (next == state.stage()) {
			return;
		}
		state.setStage(next);
		if (consumer != null) {
			consumer.queue().clear();
		}
		Vec3d c = state.blackHolePos();
		BlackHoleEntity entity = findEntity(world, state);
		if (entity != null) {
			entity.setStage(next, (float) next.radius(ConfigManager.get().radiusMultiplier));
		}
		for (ServerPlayerEntity player : world.getServer().getPlayerManager().getPlayerList()) {
			player.sendMessage(Text.translatable("message.the_end_of_everything.stage_up", next.roman(), Text.translatable(next.translationKey()))
				.formatted(Formatting.DARK_PURPLE, Formatting.BOLD), false);
			JournalManager.unlock(player, JournalEntry.forBlackHoleStage(next.level()));
			if (next.corrupts()) {
				JournalManager.unlock(player, JournalEntry.CORRUPTION);
			}
			if (player.getEntityWorld() == world) {
				world.playSound(null, player.getX(), player.getY(), player.getZ(), ModSounds.BLACK_HOLE_ROAR, SoundCategory.HOSTILE, 1.0f, 1.0f);
				ModNetworking.sendFx(player, new CosmicFxPayload(CosmicFxPayload.STAGE_UP, c.x, c.y, c.z, next.level()));
			}
		}
		updateBossBar(world, state);
		CatastropheManager.requestSync();
	}

	// ------------------------------------------------------------------ entity
	public static BlackHoleEntity findEntity(ServerWorld world, EndState state) {
		UUID uuid = state.blackHoleUuid();
		if (uuid == null) {
			return null;
		}
		Entity entity = world.getEntity(uuid);
		return entity instanceof BlackHoleEntity bh ? bh : null;
	}

	public static BlackHoleEntity spawnEntity(ServerWorld world, EndState state) {
		BlackHoleEntity entity = new BlackHoleEntity(ModEntities.BLACK_HOLE, world);
		Vec3d pos = state.blackHolePos();
		entity.setPosition(pos.x, pos.y - 0.5, pos.z);
		entity.setStage(state.stage(), (float) state.stage().radius(ConfigManager.get().radiusMultiplier));
		world.spawnEntity(entity);
		state.setBlackHoleUuid(entity.getUuid());
		missingEntityTicks = 0;
		return entity;
	}

	private static void ensureEntity(ServerWorld world, EndState state) {
		BlackHoleEntity entity = findEntity(world, state);
		Vec3d pos = state.blackHolePos();
		if (entity == null) {
			if (world.isChunkLoaded(((int) Math.floor(pos.x)) >> 4, ((int) Math.floor(pos.z)) >> 4)) {
				missingEntityTicks += 20;
				if (missingEntityTicks >= 100) {
					TheEndOfEverything.LOGGER.info("Black hole entity missing, recreating it at {}", pos);
					spawnEntity(world, state);
				}
			}
			return;
		}
		missingEntityTicks = 0;
		if (entity.getEntityPos().squaredDistanceTo(pos.x, pos.y - 0.5, pos.z) > 0.25) {
			entity.setPosition(pos.x, pos.y - 0.5, pos.z);
		}
		entity.setStage(state.stage(), (float) state.stage().radius(ConfigManager.get().radiusMultiplier));
	}

	private static void ensureTicket(ServerWorld world, Vec3d center) {
		ChunkPos pos = new ChunkPos(BlockPos.ofFloored(center));
		if (!pos.equals(ticketPos)) {
			if (ticketPos != null) {
				world.getChunkManager().removeTicket(TICKET, ticketPos, TICKET_RADIUS);
			}
			world.getChunkManager().addTicket(TICKET, pos, TICKET_RADIUS);
			ticketPos = pos;
		}
	}

	/** Keeps the chunk of the approaching white hole loaded. */
	public static void updateWhiteHoleTicket(ServerWorld world, ChunkPos pos) {
		if (!pos.equals(whiteHoleTicketPos)) {
			releaseWhiteHoleTicket(world);
			world.getChunkManager().addTicket(TICKET, pos, 1);
			whiteHoleTicketPos = pos;
		}
	}

	private static void releaseWhiteHoleTicket(ServerWorld world) {
		if (whiteHoleTicketPos != null) {
			world.getChunkManager().removeTicket(TICKET, whiteHoleTicketPos, 1);
			whiteHoleTicketPos = null;
		}
	}

	private static void watchWhiteHole(ServerWorld world, EndState state) {
		UUID uuid = state.collidingWhiteHole();
		Entity entity = uuid == null ? null : world.getEntity(uuid);
		if (entity instanceof WhiteHoleEntity && entity.isAlive()) {
			missingWhiteHoleTicks = 0;
			return;
		}
		if (++missingWhiteHoleTicks > 200) {
			missingWhiteHoleTicks = 0;
			CatastropheManager.abortCollision(world.getServer(), state);
		}
	}

	// ------------------------------------------------------------------ boss bar
	private static void updateBossBar(ServerWorld world, EndState state) {
		ModConfig config = ConfigManager.get();
		if (bossBar == null) {
			bossBar = new ServerBossBar(Text.empty(), BossBar.Color.PURPLE, BossBar.Style.NOTCHED_10);
		}
		BlackHoleStage stage = state.stage();
		bossBar.setName(Text.translatable("bossbar.the_end_of_everything.black_hole", stage.roman(), Text.translatable(stage.translationKey()),
			state.health().hp(), state.health().max()));
		bossBar.setPercent(state.health().fraction());
		bossBar.setColor(state.phase() == WorldPhase.ABSORBING ? BossBar.Color.WHITE : BossBar.Color.PURPLE);
		bossBar.setDarkenSky(stage.level() >= 4);
		bossBar.setThickenFog(stage.level() >= 5);
		Vec3d c = state.blackHolePos();
		double rangeSq = (double) config.bossBarRange * config.bossBarRange;
		for (ServerPlayerEntity player : world.getServer().getPlayerManager().getPlayerList()) {
			boolean inRange = player.getEntityWorld() == world && player.squaredDistanceTo(c) <= rangeSq;
			if (inRange && !bossBar.getPlayers().contains(player)) {
				bossBar.addPlayer(player);
			} else if (!inRange && bossBar.getPlayers().contains(player)) {
				bossBar.removePlayer(player);
			}
		}
	}

	// ------------------------------------------------------------------ teardown
	/** Removes the entity, debris, boss bar, tickets and queues (rebirth / reset). */
	public static void removeAll(ServerWorld world, EndState state) {
		BlackHoleEntity entity = findEntity(world, state);
		if (entity != null) {
			entity.discard();
		}
		for (DisplayEntity.BlockDisplayEntity debris : DEBRIS) {
			debris.discard();
		}
		DEBRIS.clear();
		if (bossBar != null) {
			bossBar.clearPlayers();
		}
		if (ticketPos != null) {
			world.getChunkManager().removeTicket(TICKET, ticketPos, TICKET_RADIUS);
			ticketPos = null;
		}
		releaseWhiteHoleTicket(world);
		if (consumer != null) {
			consumer.queue().clear();
		}
		consumer = null;
	}

	/** Called while no black hole exists: make sure nothing is left over. */
	public static void idleTick(ServerWorld world) {
		if (bossBar != null && !bossBar.getPlayers().isEmpty()) {
			bossBar.clearPlayers();
		}
		if (ticketPos != null) {
			world.getChunkManager().removeTicket(TICKET, ticketPos, TICKET_RADIUS);
			ticketPos = null;
		}
		releaseWhiteHoleTicket(world);
		if (!DEBRIS.isEmpty()) {
			DEBRIS.forEach(Entity::discard);
			DEBRIS.clear();
		}
	}

	/** Orphaned debris from a previous session is removed when it loads. */
	public static boolean isTrackedDebris(Entity entity) {
		return DEBRIS.contains(entity);
	}

	public static int queueSize() {
		return consumer == null ? 0 : consumer.queue().size();
	}

	public static double shellRadius() {
		return consumer == null ? 0 : consumer.shellRadius();
	}
}
