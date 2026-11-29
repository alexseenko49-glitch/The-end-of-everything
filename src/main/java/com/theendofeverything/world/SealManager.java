package com.theendofeverything.world;

import com.theendofeverything.TheEndOfEverything;
import com.theendofeverything.data.EndState;
import com.theendofeverything.data.WorldPhase;
import com.theendofeverything.registry.ModBlocks;
import net.minecraft.block.Block;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;

/**
 * Places the Ancient Seal once per world, three blocks below the world spawn, and watches it.
 * The block itself reports breaks ({@link com.theendofeverything.blocks.AncientSealBlock});
 * additionally a cheap periodic check of the single seal position catches removals that bypass
 * block callbacks (commands, other mods).
 */
public final class SealManager {
	private static boolean suppressBreak;

	private SealManager() {
	}

	public static boolean isSuppressed() {
		return suppressBreak;
	}

	/** Places the seal if this world never had one. */
	public static void onServerStarted(MinecraftServer server) {
		EndState state = EndState.get(server);
		if (!state.isSealPlaced()) {
			BlockPos pos = placeSeal(server, state);
			TheEndOfEverything.LOGGER.info("[The End of Everything] Ancient Seal placed at {} {} {}", pos.getX(), pos.getY(), pos.getZ());
		} else {
			BlockPos pos = state.sealPos();
			TheEndOfEverything.LOGGER.info("[The End of Everything] Ancient Seal recorded at {} {} {} (phase {})", pos.getX(), pos.getY(), pos.getZ(), state.phase());
		}
	}

	/** (Re)places the seal at spawn - 3. */
	public static BlockPos placeSeal(MinecraftServer server, EndState state) {
		ServerWorld overworld = server.getOverworld();
		BlockPos spawn = overworld.getSpawnPoint().getPos();
		int y = Math.max(overworld.getBottomY() + 1, Math.min(overworld.getTopYInclusive() - 1, spawn.getY() - 3));
		BlockPos pos = new BlockPos(spawn.getX(), y, spawn.getZ());
		return placeSealAt(overworld, state, pos);
	}

	public static BlockPos placeSealAt(ServerWorld world, EndState state, BlockPos pos) {
		world.getChunk(pos); // force-load the chunk synchronously
		suppressBreak = true;
		try {
			world.setBlockState(pos, ModBlocks.ANCIENT_SEAL.getDefaultState(), Block.NOTIFY_ALL);
		} finally {
			suppressBreak = false;
		}
		state.setSeal(pos);
		return pos;
	}

	/** Removes the seal without triggering the event (admin reset). */
	public static void removeSealSilently(ServerWorld world, BlockPos pos) {
		if (world.getBlockState(pos).isOf(ModBlocks.ANCIENT_SEAL)) {
			suppressBreak = true;
			try {
				world.setBlockState(pos, net.minecraft.block.Blocks.STONE.getDefaultState(), Block.NOTIFY_ALL);
			} finally {
				suppressBreak = false;
			}
		}
	}

	/** Periodic watchdog: the seal vanished without a callback → treat as broken. */
	public static void tick(MinecraftServer server, EndState state, long tick) {
		if (tick % 20 != 0 || !state.isSealPlaced() || state.phase() != WorldPhase.DORMANT) {
			return;
		}
		ServerWorld overworld = server.getOverworld();
		BlockPos pos = state.sealPos();
		if (!overworld.isChunkLoaded(pos.getX() >> 4, pos.getZ() >> 4)) {
			return;
		}
		if (!overworld.getBlockState(pos).isOf(ModBlocks.ANCIENT_SEAL)) {
			CatastropheManager.onSealBroken(overworld, pos, null);
		}
	}
}
