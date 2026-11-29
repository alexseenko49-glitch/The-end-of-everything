package com.theendofeverything.events;

import com.theendofeverything.anomalies.SmallBlackHoleSpawner;
import com.theendofeverything.config.ConfigManager;
import com.theendofeverything.config.ModConfig;
import com.theendofeverything.data.EndState;
import com.theendofeverything.data.JournalEntry;
import com.theendofeverything.entities.CosmicFragmentEntity;
import com.theendofeverything.networking.CosmicFxPayload;
import com.theendofeverything.networking.ModNetworking;
import com.theendofeverything.sounds.ModSounds;
import com.theendofeverything.world.CatastropheManager;
import com.theendofeverything.world.JournalManager;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.Heightmap;

import java.util.ArrayList;
import java.util.List;

/**
 * Random cosmic events. While the black hole is active an event happens on average every
 * {@code cosmicEventIntervalTicks}; in calm worlds only the rare ones (Star Fall, Void Whispers)
 * happen, on average every {@code cosmicEventDormantIntervalTicks}. Every event is announced with
 * the cosmic_event sound and an action bar message to the affected players (max 8 per event).
 */
public final class CosmicEventManager {
	private static final Random RANDOM = Random.create();
	private static final int MAX_TARGETS = 8;

	private CosmicEventManager() {
	}

	public static void tick(MinecraftServer server, EndState state, long tick) {
		ModConfig config = ConfigManager.get();
		if (!config.cosmicEventsEnabled || tick % 20 != 0) {
			return;
		}
		boolean catastrophe = state.phase().isCatastrophe();
		// Events become more frequent as the black hole grows (stage I: x0.8 ... stage V: x2.0).
		double interval = catastrophe ? config.cosmicEventIntervalTicks / (0.5 + 0.3 * state.stage().level())
			: config.cosmicEventDormantIntervalTicks;
		// rolled once per second: chance = 20 / interval
		if (RANDOM.nextDouble() >= 20.0 / interval) {
			return;
		}
		List<CosmicEventType> pool = new ArrayList<>();
		for (CosmicEventType type : CosmicEventType.values()) {
			if (catastrophe || type.rare()) {
				pool.add(type);
			}
		}
		trigger(server, state, pool.get(RANDOM.nextInt(pool.size())));
	}

	/** Runs an event now (also used by tests/commands). */
	public static void trigger(MinecraftServer server, EndState state, CosmicEventType type) {
		ServerWorld overworld = server.getOverworld();
		List<ServerPlayerEntity> targets = new ArrayList<>();
		for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
			if (!player.isSpectator() && targets.size() < MAX_TARGETS
				&& (player.getEntityWorld() == overworld || type == CosmicEventType.VOID_WHISPERS)) {
				targets.add(player);
			}
		}
		if (targets.isEmpty()) {
			return;
		}
		for (ServerPlayerEntity player : targets) {
			player.sendMessage(Text.translatable(type.translationKey()).formatted(Formatting.LIGHT_PURPLE, Formatting.ITALIC), true);
			CatastropheManager.playToPlayer(player, ModSounds.COSMIC_EVENT, 1.0f, 0.9f + RANDOM.nextFloat() * 0.2f);
			ModNetworking.sendFx(player, new CosmicFxPayload(CosmicFxPayload.COSMIC_EVENT, player.getX(), player.getY(), player.getZ(), type.ordinal()));
			JournalManager.unlock(player, JournalEntry.COSMIC_EVENTS);
			switch (type) {
				case METEOR_RAIN -> meteors(player);
				case GRAVITY_FLUX -> gravityFlux(player, state);
				case BLACKOUT -> player.addStatusEffect(new StatusEffectInstance(StatusEffects.DARKNESS, 200, 0, false, false, true));
				case STAR_FALL -> { }
				case VOID_WHISPERS -> whispers(player);
			}
		}
		if (type == CosmicEventType.STAR_FALL) {
			starFall(targets.get(RANDOM.nextInt(targets.size())));
		}
	}

	private static void meteors(ServerPlayerEntity player) {
		ServerWorld world = player.getEntityWorld();
		int count = 3 + RANDOM.nextInt(4);
		for (int i = 0; i < count; i++) {
			double x = player.getX() + (RANDOM.nextDouble() * 2 - 1) * 28;
			double z = player.getZ() + (RANDOM.nextDouble() * 2 - 1) * 28;
			double y = Math.min(world.getTopYInclusive() - 2, player.getY() + 50 + RANDOM.nextInt(20));
			if (!world.isChunkLoaded(((int) Math.floor(x)) >> 4, ((int) Math.floor(z)) >> 4)) {
				continue;
			}
			CosmicFragmentEntity meteor = CosmicFragmentEntity.create(world, x, y, z, false);
			meteor.setVelocity((RANDOM.nextDouble() - 0.5) * 0.4, -1.2, (RANDOM.nextDouble() - 0.5) * 0.4);
			world.spawnEntity(meteor);
		}
	}

	private static void gravityFlux(ServerPlayerEntity player, EndState state) {
		boolean near = state.phase().hasBlackHole()
			&& player.getEntityPos().squaredDistanceTo(state.blackHolePos()) < Math.pow(state.stage().pullRadius(ConfigManager.get().radiusMultiplier) * 2 + 64, 2);
		if (near || RANDOM.nextBoolean()) {
			player.addStatusEffect(new StatusEffectInstance(StatusEffects.LEVITATION, 60, 0, false, true, true));
		}
		player.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOW_FALLING, 200, 0, false, true, true));
	}

	private static void whispers(ServerPlayerEntity player) {
		CatastropheManager.playToPlayer(player, ModSounds.ANOMALY_WHISPER, 1.0f, 0.8f);
		player.addStatusEffect(new StatusEffectInstance(StatusEffects.NAUSEA, 120, 0, false, false, true));
		if (RANDOM.nextFloat() < 0.25f && ConfigManager.get().smallHolesEnabled) {
			SmallBlackHoleSpawner.trySpawnNear(player.getEntityWorld(), player.getBlockPos(), 4);
		}
	}

	private static void starFall(ServerPlayerEntity player) {
		ServerWorld world = player.getEntityWorld();
		for (int attempt = 0; attempt < 6; attempt++) {
			double angle = RANDOM.nextDouble() * Math.PI * 2;
			double dist = 16 + RANDOM.nextDouble() * 32;
			double x = player.getX() + Math.cos(angle) * dist;
			double z = player.getZ() + Math.sin(angle) * dist;
			int bx = (int) Math.floor(x);
			int bz = (int) Math.floor(z);
			if (!world.isChunkLoaded(bx >> 4, bz >> 4)) {
				continue;
			}
			int top = world.getTopY(Heightmap.Type.MOTION_BLOCKING, bx, bz);
			double y = Math.min(world.getTopYInclusive() - 2, top + 70);
			CosmicFragmentEntity star = CosmicFragmentEntity.create(world, x, y, z, true);
			Vec3d v = new Vec3d((RANDOM.nextDouble() - 0.5) * 0.3, -0.9, (RANDOM.nextDouble() - 0.5) * 0.3);
			star.setVelocity(v);
			world.spawnEntity(star);
			player.sendMessage(Text.translatable("message.the_end_of_everything.star_fall", (int) dist).formatted(Formatting.AQUA), false);
			return;
		}
	}
}
