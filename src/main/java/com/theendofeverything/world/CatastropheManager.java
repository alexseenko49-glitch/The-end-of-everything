package com.theendofeverything.world;

import com.theendofeverything.TheEndOfEverything;
import com.theendofeverything.anomalies.SmallBlackHoleSpawner;
import com.theendofeverything.blackhole.BlackHoleManager;
import com.theendofeverything.blackhole.BlackHoleStage;
import com.theendofeverything.blackhole.HitMath;
import com.theendofeverything.config.ConfigManager;
import com.theendofeverything.config.ModConfig;
import com.theendofeverything.data.EndState;
import com.theendofeverything.data.JournalEntry;
import com.theendofeverything.data.WorldPhase;
import com.theendofeverything.entities.EnergyProjectileEntity;
import com.theendofeverything.entities.WhiteHoleEntity;
import com.theendofeverything.events.CosmicEventManager;
import com.theendofeverything.networking.CosmicFxPayload;
import com.theendofeverything.networking.ModNetworking;
import com.theendofeverything.registry.ModParticles;
import com.theendofeverything.sounds.ModSounds;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.network.packet.s2c.play.PlaySoundS2CPacket;
import net.minecraft.network.packet.s2c.play.SubtitleS2CPacket;
import net.minecraft.network.packet.s2c.play.TitleFadeS2CPacket;
import net.minecraft.network.packet.s2c.play.TitleS2CPacket;
import net.minecraft.registry.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.Vec3d;

/**
 * Orchestrates the global catastrophe state machine ({@link WorldPhase}) on the server:
 * seal break → countdown → black hole → collision/absorption or bow kill → rebirth (SAVED).
 * All transitions go through {@link EndState} so they persist across restarts. Runs once per
 * server tick (END_SERVER_TICK) and delegates heavy work to bounded subsystems.
 */
public final class CatastropheManager {
	private static long tick;
	private static boolean syncRequested;

	private CatastropheManager() {
	}

	public static void requestSync() {
		syncRequested = true;
	}

	public static long currentTick() {
		return tick;
	}

	// ------------------------------------------------------------------ tick
	public static void tick(MinecraftServer server) {
		tick++;
		EndState state = EndState.get(server);
		ServerWorld overworld = server.getOverworld();
		switch (state.phase()) {
			case COUNTDOWN -> tickCountdown(server, state);
			case ACTIVE, COLLISION, ABSORBING -> BlackHoleManager.tick(overworld, state);
			default -> BlackHoleManager.idleTick(overworld);
		}
		SealManager.tick(server, state, tick);
		SmallBlackHoleSpawner.tick(server, state, tick);
		CosmicEventManager.tick(server, state, tick);
		JournalManager.tickPlayers(server, state, tick);
		if (syncRequested || tick % 20 == 0) {
			syncRequested = false;
			ModNetworking.broadcastState(server);
		}
	}

	private static void tickCountdown(MinecraftServer server, EndState state) {
		int left = state.countdownTicksLeft() - 1;
		state.setCountdownTicksLeft(left);
		if (left <= 0) {
			spawnBlackHole(server);
			return;
		}
		int seconds = left / 20;
		if (left % 20 == 0 && (seconds == 60 || seconds == 30 || seconds <= 10)) {
			Text text = Text.translatable("message.the_end_of_everything.countdown", seconds).formatted(Formatting.DARK_RED, Formatting.BOLD);
			for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
				player.sendMessage(text, true);
			}
		}
	}

	// ------------------------------------------------------------------ seal & countdown
	public static void onSealBroken(ServerWorld world, BlockPos pos, PlayerEntity breaker) {
		MinecraftServer server = world.getServer();
		if (world != server.getOverworld()) {
			return;
		}
		EndState state = EndState.get(server);
		if (state.phase() != WorldPhase.DORMANT && state.phase() != WorldPhase.SAVED) {
			return;
		}
		state.setSeal(pos);
		Text cause = breaker != null
			? Text.translatable("message.the_end_of_everything.seal_broken_by", breaker.getDisplayName())
			: Text.translatable("message.the_end_of_everything.seal_broken");
		startCountdown(server, cause);
		world.spawnParticles(ModParticles.COSMIC_FLASH, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 1, 0, 0, 0, 0);
		world.spawnParticles(ModParticles.VOID_PARTICLE, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 60, 1, 1, 1, 0.2);
	}

	public static boolean startCountdown(MinecraftServer server, Text cause) {
		EndState state = EndState.get(server);
		if (!state.transition(WorldPhase.COUNTDOWN)) {
			return false;
		}
		int ticks = ConfigManager.get().countdownTicks();
		state.startCountdown(ticks);
		TheEndOfEverything.LOGGER.info("[The End of Everything] Seal broken - countdown of {} ticks started", ticks);
		BlockPos seal = state.sealPos();
		for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
			player.sendMessage(cause.copy().formatted(Formatting.DARK_PURPLE, Formatting.BOLD), false);
			player.sendMessage(Text.translatable("message.the_end_of_everything.countdown_started", ticks / 20).formatted(Formatting.RED), false);
			playToPlayer(player, ModSounds.SEAL_BREAK, 1.0f, 1.0f);
			ModNetworking.sendFx(player, new CosmicFxPayload(CosmicFxPayload.SEAL_BROKEN, seal.getX() + 0.5, seal.getY() + 0.5, seal.getZ() + 0.5, 0));
			JournalManager.unlock(player, JournalEntry.SEAL);
			JournalManager.unlock(player, JournalEntry.COUNTDOWN);
		}
		requestSync();
		return true;
	}

	/** Ends the countdown immediately (command / test helper). */
	public static boolean skipCountdown(MinecraftServer server) {
		EndState state = EndState.get(server);
		if (state.phase() == WorldPhase.DORMANT || state.phase() == WorldPhase.SAVED) {
			startCountdown(server, Text.translatable("message.the_end_of_everything.seal_broken"));
		}
		if (state.phase() != WorldPhase.COUNTDOWN) {
			return false;
		}
		spawnBlackHole(server);
		return true;
	}

	public static void spawnBlackHole(MinecraftServer server) {
		EndState state = EndState.get(server);
		if (!state.transition(WorldPhase.ACTIVE)) {
			return;
		}
		ModConfig config = ConfigManager.get();
		ServerWorld world = server.getOverworld();
		BlockPos seal = state.sealPos();
		double y = Math.min(world.getTopYInclusive() - 8, seal.getY() + config.blackHoleSpawnHeight + 0.5);
		state.setCountdownTicksLeft(0);
		state.setBlackHolePos(new Vec3d(seal.getX() + 0.5, y, seal.getZ() + 0.5));
		state.setStage(BlackHoleStage.AWAKENING);
		state.resetHealth(config.blackHoleMaxHp);
		BlackHoleManager.resetTransient();
		BlackHoleManager.spawnEntity(world, state);
		TheEndOfEverything.LOGGER.info("[The End of Everything] The black hole has formed at {}", state.blackHolePos());
		Text title = Text.translatable("message.the_end_of_everything.black_hole_formed").formatted(Formatting.DARK_PURPLE, Formatting.BOLD);
		for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
			player.sendMessage(title, false);
			playToPlayer(player, ModSounds.BLACK_HOLE_SPAWN, 1.0f, 1.0f);
			JournalManager.unlock(player, JournalEntry.STAGE_AWAKENING);
		}
		requestSync();
	}

	// ------------------------------------------------------------------ damage & rebirth
	/**
	 * Lowers the black hole's HP. When it reaches 0 the rebirth runs exactly once.
	 *
	 * @return true if HP was lowered
	 */
	public static boolean damageBlackHole(MinecraftServer server, int amount, Text saviour) {
		EndState state = EndState.get(server);
		if (!state.phase().hasBlackHole() || amount <= 0 || state.health().isDefeated()) {
			return false;
		}
		boolean killed = state.health().damage(amount);
		state.markDirty();
		requestSync();
		if (killed) {
			rebirth(server, saviour);
		}
		return true;
	}

	/** Admin HP override; 0 triggers the rebirth. */
	public static void setBlackHoleHp(MinecraftServer server, int hp, Text saviour) {
		EndState state = EndState.get(server);
		if (!state.phase().hasBlackHole()) {
			return;
		}
		boolean killed = state.health().set(hp);
		state.markDirty();
		requestSync();
		if (killed) {
			rebirth(server, saviour);
		}
	}

	public static void rebirth(MinecraftServer server, Text saviour) {
		EndState state = EndState.get(server);
		WorldPhase phase = state.phase();
		if (!phase.hasBlackHole()) {
			return;
		}
		ServerWorld world = server.getOverworld();
		Vec3d pos = state.blackHolePos();
		BlackHoleManager.removeAll(world, state);
		if (state.collidingWhiteHole() != null && world.getEntity(state.collidingWhiteHole()) instanceof WhiteHoleEntity wh) {
			wh.onRebirth();
		}
		state.clearBlackHole();
		state.transition(WorldPhase.SAVED);
		state.markSaved(saviour == null ? "" : saviour.getString());
		TheEndOfEverything.LOGGER.info("[The End of Everything] The black hole has been destroyed - world saved");

		TitleFadeS2CPacket fade = new TitleFadeS2CPacket(10, 120, 40);
		TitleS2CPacket title = new TitleS2CPacket(Text.translatable("title.the_end_of_everything.world_saved").formatted(Formatting.WHITE, Formatting.BOLD));
		SubtitleS2CPacket subtitle = new SubtitleS2CPacket(Text.translatable("title.the_end_of_everything.balance_restored").formatted(Formatting.AQUA));
		for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
			player.networkHandler.sendPacket(fade);
			player.networkHandler.sendPacket(subtitle);
			player.networkHandler.sendPacket(title);
			playToPlayer(player, ModSounds.COSMIC_REBIRTH, 1.0f, 1.0f);
			if (saviour != null) {
				player.sendMessage(Text.translatable("message.the_end_of_everything.saved_by", saviour).formatted(Formatting.GOLD), false);
			}
			if (player.getEntityWorld() == world) {
				ModNetworking.sendFx(player, new CosmicFxPayload(CosmicFxPayload.REBIRTH_FLASH, pos.x, pos.y, pos.z, 0));
			}
			JournalManager.unlock(player, JournalEntry.REBIRTH);
		}
		world.spawnParticles(ModParticles.COSMIC_FLASH, true, true, pos.x, pos.y, pos.z, 6, 3, 3, 3, 0);
		world.spawnParticles(ModParticles.WHITE_SPARK, true, true, pos.x, pos.y, pos.z, 300, 8, 8, 8, 0.6);
		requestSync();
	}

	/** Full reset to DORMANT (admin). The seal is re-placed at spawn. */
	public static void reset(MinecraftServer server) {
		EndState state = EndState.get(server);
		ServerWorld world = server.getOverworld();
		BlackHoleManager.removeAll(world, state);
		BlackHoleManager.resetTransient();
		state.resetAll();
		SealManager.placeSeal(server, state);
		requestSync();
	}

	public static boolean setStage(MinecraftServer server, int level) {
		EndState state = EndState.get(server);
		if (!state.phase().hasBlackHole()) {
			return false;
		}
		BlackHoleManager.evolve(server.getOverworld(), state, BlackHoleStage.fromLevel(level));
		return true;
	}

	// ------------------------------------------------------------------ bow hits
	/** Swept-sphere confirmed hit test between an energy projectile and the event horizon. */
	public static void onProjectileTick(ServerWorld world, EnergyProjectileEntity projectile, Vec3d from, Vec3d to) {
		MinecraftServer server = world.getServer();
		if (world != server.getOverworld()) {
			return;
		}
		EndState state = EndState.get(server);
		if (!state.phase().hasBlackHole()) {
			return;
		}
		Vec3d c = state.blackHolePos();
		double r = state.stage().coreRadius();
		if (!HitMath.segmentIntersectsSphere(from.x, from.y, from.z, to.x, to.y, to.z, c.x, c.y, c.z, r)) {
			return;
		}
		projectile.markSpent();
		Entity owner = projectile.getOwner();
		Text saviour = owner != null ? owner.getDisplayName() : null;
		damageBlackHole(server, 1, saviour);
		Vec3d hit = to;
		world.spawnParticles(ModParticles.COSMIC_FLASH, true, true, hit.x, hit.y, hit.z, 2, 0.5, 0.5, 0.5, 0);
		world.spawnParticles(ModParticles.GRAVITY_DISTORTION, true, false, hit.x, hit.y, hit.z, 30, r * 0.5, r * 0.5, r * 0.5, 0.2);
		world.playSound(null, c.x, c.y, c.z, ModSounds.BLACK_HOLE_HIT, SoundCategory.HOSTILE, 6.0f, 1.0f);
		if (owner instanceof ServerPlayerEntity shooter && shooter.getEntityWorld() == world) {
			Vec3d away = shooter.getEntityPos().subtract(c);
			double len = away.length();
			if (len > 0.01) {
				shooter.addVelocity(away.x / len * 0.9, 0.35, away.z / len * 0.9);
				shooter.knockedBack = true;
			}
			playToPlayer(shooter, ModSounds.BLACK_HOLE_HIT, 1.0f, 1.2f);
			shooter.sendMessage(Text.translatable("message.the_end_of_everything.black_hole_hit", state.health().hp(), state.health().max())
				.formatted(Formatting.LIGHT_PURPLE), true);
			ModNetworking.sendFx(shooter, new CosmicFxPayload(CosmicFxPayload.BLACK_HOLE_HIT, hit.x, hit.y, hit.z, state.health().hp()));
		}
		projectile.discard();
	}

	// ------------------------------------------------------------------ white hole collision
	public static boolean tryBeginCollision(ServerWorld world, WhiteHoleEntity whiteHole) {
		MinecraftServer server = world.getServer();
		EndState state = EndState.get(server);
		if (state.phase() != WorldPhase.ACTIVE || world != server.getOverworld()) {
			return false;
		}
		double range = ConfigManager.get().whiteHoleDetectionRange;
		if (whiteHole.getEntityPos().squaredDistanceTo(state.blackHolePos()) > range * range) {
			return false;
		}
		if (!state.transition(WorldPhase.COLLISION)) {
			return false;
		}
		state.setCollidingWhiteHole(whiteHole.getUuid());
		for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
			player.sendMessage(Text.translatable("message.the_end_of_everything.collision_begins").formatted(Formatting.AQUA, Formatting.BOLD), false);
		}
		requestSync();
		return true;
	}

	/**
	 * Drives a white hole in COLLISION/ABSORBING mode.
	 *
	 * @return false if the white hole should go back to normal behaviour
	 */
	public static boolean tickCollidingWhiteHole(ServerWorld world, WhiteHoleEntity whiteHole) {
		MinecraftServer server = world.getServer();
		EndState state = EndState.get(server);
		WorldPhase phase = state.phase();
		if ((phase != WorldPhase.COLLISION && phase != WorldPhase.ABSORBING) || !whiteHole.getUuid().equals(state.collidingWhiteHole())) {
			return false;
		}
		if (world != server.getOverworld()) {
			abortCollision(server, state);
			return false;
		}
		BlackHoleManager.updateWhiteHoleTicket(world, new ChunkPos(whiteHole.getBlockPos()));
		Vec3d center = state.blackHolePos();
		Vec3d pos = whiteHole.getEntityPos().add(0, whiteHole.getHeight() * 0.5, 0);
		Vec3d delta = center.subtract(pos);
		double dist = delta.length();
		double horizon = state.stage().coreRadius() + 2.0 + whiteHole.getWidth() * 0.5;
		if (phase == WorldPhase.COLLISION) {
			whiteHole.setMode(WhiteHoleEntity.MODE_COLLISION);
			double speed = Math.min(1.4, Math.max(0.25, (dist - horizon) * 0.08));
			whiteHole.setVelocity(delta.multiply(speed / Math.max(0.01, dist)));
			if (whiteHole.age % 4 == 0) {
				world.spawnParticles(ModParticles.WHITE_SPARK, true, false, pos.x, pos.y, pos.z, 4, 0.5, 0.5, 0.5, 0.05);
			}
			if (dist <= horizon) {
				state.transition(WorldPhase.ABSORBING);
				whiteHole.setMode(WhiteHoleEntity.MODE_ABSORBING);
				for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
					player.sendMessage(Text.translatable("message.the_end_of_everything.absorbing").formatted(Formatting.WHITE, Formatting.BOLD), false);
				}
				world.playSound(null, center.x, center.y, center.z, ModSounds.WHITE_HOLE_EVOLVE, SoundCategory.NEUTRAL, 8.0f, 0.6f);
				requestSync();
			}
		} else {
			whiteHole.setMode(WhiteHoleEntity.MODE_ABSORBING);
			double angle = whiteHole.age * 0.01;
			Vec3d orbit = center.add(Math.cos(angle) * horizon, Math.sin(whiteHole.age * 0.03) * 1.5, Math.sin(angle) * horizon);
			Vec3d move = orbit.subtract(pos);
			whiteHole.setVelocity(move.multiply(0.2));
			if (whiteHole.age % 2 == 0) {
				for (int i = 1; i <= 8; i++) {
					Vec3d p = pos.add(delta.multiply(i / 9.0));
					world.spawnParticles(ModParticles.WHITE_SPARK, true, false, p.x, p.y, p.z, 1, 0.15, 0.15, 0.15, 0.02);
				}
			}
		}
		return true;
	}

	public static void abortCollision(MinecraftServer server, EndState state) {
		if (state.phase() == WorldPhase.COLLISION || state.phase() == WorldPhase.ABSORBING) {
			state.transition(WorldPhase.ACTIVE);
			state.setCollidingWhiteHole(null);
			for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
				player.sendMessage(Text.translatable("message.the_end_of_everything.collision_aborted").formatted(Formatting.GRAY), false);
			}
			requestSync();
		}
	}

	/** Name credited for a rebirth caused by absorption: the white hole's owner. */
	public static Text whiteHoleSaviourName(ServerWorld world, EndState state) {
		if (state.collidingWhiteHole() != null && world.getEntity(state.collidingWhiteHole()) instanceof WhiteHoleEntity wh && wh.getOwnerUuid() != null) {
			ServerPlayerEntity owner = world.getServer().getPlayerManager().getPlayer(wh.getOwnerUuid());
			if (owner != null) {
				return owner.getDisplayName();
			}
		}
		return Text.translatable("entity.the_end_of_everything.white_hole");
	}

	// ------------------------------------------------------------------ util
	public static void playToPlayer(ServerPlayerEntity player, SoundEvent sound, float volume, float pitch) {
		player.networkHandler.sendPacket(new PlaySoundS2CPacket(Registries.SOUND_EVENT.getEntry(sound), SoundCategory.MASTER,
			player.getX(), player.getEyeY(), player.getZ(), volume, pitch, player.getRandom().nextLong()));
	}
}
