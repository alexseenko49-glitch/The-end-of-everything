package com.theendofeverything.anomalies;

import com.theendofeverything.config.ConfigManager;
import com.theendofeverything.config.ModConfig;
import com.theendofeverything.data.EndState;
import com.theendofeverything.entities.SmallBlackHoleEntity;
import com.theendofeverything.registry.ModEntities;
import com.theendofeverything.registry.ModParticles;
import com.theendofeverything.sounds.ModSounds;
import net.minecraft.entity.SpawnReason;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.Heightmap;

import java.util.List;

/**
 * Periodic small black hole spawner. Every {@code smallHolesIntervalTicks} it rolls a chance
 * (higher during the catastrophe); if under the world cap it picks a random player and tries a
 * few surface or cave positions 32–96 blocks away, never within 24 blocks of any player and only
 * in loaded chunks inside the world border.
 */
public final class SmallBlackHoleSpawner {
	private static final Random RANDOM = Random.create();

	private SmallBlackHoleSpawner() {
	}

	public static void tick(MinecraftServer server, EndState state, long tick) {
		ModConfig config = ConfigManager.get();
		boolean catastrophe = state.phase().isCatastrophe();
		// attempts happen twice as often while the catastrophe is active
		int interval = catastrophe ? Math.max(20, config.smallHolesIntervalTicks / 2) : config.smallHolesIntervalTicks;
		if (!config.smallHolesEnabled || tick % interval != 0) {
			return;
		}
		if (!catastrophe && !config.smallHolesBeforeEvent) {
			return;
		}
		if (RANDOM.nextDouble() >= (catastrophe ? config.smallHolesChanceCatastrophe : config.smallHolesChance)) {
			return;
		}
		if (AnomalyTracker.smallHoles().size() >= config.smallHolesMax) {
			return;
		}
		List<ServerPlayerEntity> players = server.getPlayerManager().getPlayerList().stream().filter(p -> !p.isSpectator()).toList();
		if (players.isEmpty()) {
			return;
		}
		ServerPlayerEntity target = players.get(RANDOM.nextInt(players.size()));
		trySpawnNear(target.getEntityWorld(), target.getBlockPos(), 8);
	}

	/** @return the spawned entity or null */
	public static SmallBlackHoleEntity trySpawnNear(ServerWorld world, BlockPos origin, int attempts) {
		for (int i = 0; i < attempts; i++) {
			double angle = RANDOM.nextDouble() * Math.PI * 2;
			double dist = 32 + RANDOM.nextDouble() * 64;
			int x = origin.getX() + (int) Math.round(Math.cos(angle) * dist);
			int z = origin.getZ() + (int) Math.round(Math.sin(angle) * dist);
			if (!world.isChunkLoaded(x >> 4, z >> 4)) {
				continue;
			}
			int surface = world.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, x, z);
			int y;
			if (RANDOM.nextFloat() < 0.35f && surface - world.getBottomY() > 24) {
				y = findCave(world, x, z, surface);
				if (y == Integer.MIN_VALUE) {
					y = surface + 2;
				}
			} else {
				y = surface + 2 + RANDOM.nextInt(4);
			}
			BlockPos pos = new BlockPos(x, y, z);
			if (world.isOutOfHeightLimit(y) || !world.getWorldBorder().contains(pos) || !world.getBlockState(pos).isAir()
				|| !world.getBlockState(pos.up()).isAir()) {
				continue;
			}
			if (world.getClosestPlayer(x + 0.5, y + 0.5, z + 0.5, 24, false) != null) {
				continue;
			}
			SmallBlackHoleEntity spawned = spawnAt(world, pos);
			if (spawned != null) {
				return spawned;
			}
		}
		return null;
	}

	public static SmallBlackHoleEntity spawnAt(ServerWorld world, BlockPos pos) {
		SmallBlackHoleEntity hole = ModEntities.SMALL_BLACK_HOLE.create(world, SpawnReason.EVENT);
		if (hole == null) {
			return null;
		}
		hole.refreshPositionAndAngles(pos.getX() + 0.5, pos.getY() + 0.2, pos.getZ() + 0.5, RANDOM.nextFloat() * 360f, 0f);
		if (!world.spawnEntity(hole)) {
			return null;
		}
		world.spawnParticles(ModParticles.VOID_PARTICLE, pos.getX() + 0.5, pos.getY() + 0.7, pos.getZ() + 0.5, 20, 0.5, 0.5, 0.5, 0.1);
		world.playSound(null, pos, ModSounds.SMALL_BLACK_HOLE_AMBIENT, SoundCategory.HOSTILE, 1.5f, 0.7f);
		return hole;
	}

	private static int findCave(ServerWorld world, int x, int z, int surface) {
		BlockPos.Mutable m = new BlockPos.Mutable();
		int bottom = world.getBottomY() + 4;
		for (int tries = 0; tries < 12; tries++) {
			int y = bottom + RANDOM.nextInt(Math.max(1, surface - 12 - bottom));
			m.set(x, y, z);
			if (world.getBlockState(m).isAir() && world.getBlockState(m.up()).isAir() && !world.getBlockState(m.down()).isAir()) {
				return y + 1 > surface ? Integer.MIN_VALUE : y;
			}
		}
		return Integer.MIN_VALUE;
	}
}
