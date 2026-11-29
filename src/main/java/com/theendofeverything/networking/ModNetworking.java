package com.theendofeverything.networking;

import com.theendofeverything.config.ConfigManager;
import com.theendofeverything.data.EndState;
import com.theendofeverything.data.JournalEntry;
import com.theendofeverything.data.WorldPhase;
import com.theendofeverything.blackhole.BlackHoleStage;
import com.theendofeverything.entities.WhiteHoleEntity;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.Entity;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Registers all S2C payloads (common init) and provides server-side send helpers. Everything is
 * server authoritative: clients only receive state snapshots and one-shot effects.
 */
public final class ModNetworking {
	private ModNetworking() {
	}

	public static void registerPayloads() {
		PayloadTypeRegistry.playS2C().register(WorldStatePayload.ID, WorldStatePayload.CODEC);
		PayloadTypeRegistry.playS2C().register(JournalSyncPayload.ID, JournalSyncPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(DetectorPayload.ID, DetectorPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(CosmicFxPayload.ID, CosmicFxPayload.CODEC);
	}

	public static WorldStatePayload buildState(MinecraftServer server) {
		EndState state = EndState.get(server);
		WorldPhase phase = state.phase();
		BlackHoleStage stage = state.stage();
		double mult = ConfigManager.get().radiusMultiplier;
		Vec3d pos = state.blackHolePos();
		Vec3d white = Vec3d.ZERO;
		boolean absorbing = false;
		if ((phase == WorldPhase.COLLISION || phase == WorldPhase.ABSORBING) && state.collidingWhiteHole() != null) {
			ServerWorld overworld = server.getOverworld();
			Entity wh = overworld.getEntity(state.collidingWhiteHole());
			if (wh instanceof WhiteHoleEntity) {
				white = wh.getEntityPos().add(0, wh.getHeight() * 0.5, 0);
				absorbing = phase == WorldPhase.ABSORBING;
			}
		}
		float progress = stage.isFinal() ? 1f : Math.min(1f, state.stageTicks() / (float) ConfigManager.get().stageDurationTicks(stage.level()));
		return new WorldStatePayload(phase.ordinal(), state.countdownTicksLeft(), Math.max(1, state.countdownTotal()), phase.hasBlackHole(),
			server.getOverworld().getRegistryKey().getValue().toString(), pos.x, pos.y, pos.z, stage.level(), (float) stage.radius(mult),
			(float) stage.coreRadius(), (float) stage.pullRadius(mult), state.health().hp(), state.health().max(), progress, absorbing,
			white.x, white.y, white.z);
	}

	public static void broadcastState(MinecraftServer server) {
		WorldStatePayload payload = buildState(server);
		for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
			if (ServerPlayNetworking.canSend(player, WorldStatePayload.ID)) {
				ServerPlayNetworking.send(player, payload);
			}
		}
	}

	public static void sendState(ServerPlayerEntity player) {
		if (ServerPlayNetworking.canSend(player, WorldStatePayload.ID)) {
			ServerPlayNetworking.send(player, buildState(player.getEntityWorld().getServer()));
		}
	}

	public static void sendJournal(ServerPlayerEntity player, boolean open) {
		if (!ServerPlayNetworking.canSend(player, JournalSyncPayload.ID)) {
			return;
		}
		Set<JournalEntry> unlocked = EndState.get(player.getEntityWorld().getServer()).discoveries(player.getUuid());
		List<String> ids = new ArrayList<>(unlocked.size());
		for (JournalEntry entry : unlocked) {
			ids.add(entry.id());
		}
		ServerPlayNetworking.send(player, new JournalSyncPayload(ids, open));
	}

	public static void sendDetector(ServerPlayerEntity player, DetectorPayload payload) {
		if (ServerPlayNetworking.canSend(player, DetectorPayload.ID)) {
			ServerPlayNetworking.send(player, payload);
		}
	}

	public static void sendFx(ServerPlayerEntity player, CosmicFxPayload payload) {
		if (ServerPlayNetworking.canSend(player, CosmicFxPayload.ID)) {
			ServerPlayNetworking.send(player, payload);
		}
	}
}
