package com.theendofeverything.world;

import com.theendofeverything.registry.ModBlocks;
import com.theendofeverything.registry.ModParticles;
import com.theendofeverything.registry.ModTags;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.Heightmap;

/**
 * World corruption around the black hole: a bounded number of random samples per tick in a ring
 * just outside the consumption radius converts grass/dirt → corrupted dirt, stone/deepslate →
 * void stone, leaves → air/cosmic ash, sand → cosmic ash, with occasional anomalous crystal and
 * singularity residue growth. A stage V white hole runs {@link #cleanse} to reverse it.
 */
public final class CorruptionManager {
	private static final BlockPos.Mutable MUTABLE = new BlockPos.Mutable();

	private CorruptionManager() {
	}

	public static void tickRing(ServerWorld world, Vec3d center, double radius, int budget, Random random) {
		double inner = radius + 1.0;
		double outer = Math.min(radius + 600, radius + Math.max(8.0, radius * 0.6));
		for (int i = 0; i < budget; i++) {
			double angle = random.nextDouble() * Math.PI * 2;
			double dist = inner + random.nextDouble() * (outer - inner);
			int x = (int) Math.floor(center.x + Math.cos(angle) * dist);
			int z = (int) Math.floor(center.z + Math.sin(angle) * dist);
			if (!world.isChunkLoaded(x >> 4, z >> 4)) {
				continue;
			}
			int y;
			boolean surface = random.nextFloat() < 0.6f;
			if (surface) {
				y = world.getTopY(Heightmap.Type.WORLD_SURFACE, x, z) - 1;
			} else {
				double h = Math.min(64, outer * 0.5);
				y = (int) Math.floor(center.y + (random.nextDouble() * 2 - 1) * h);
			}
			if (world.isOutOfHeightLimit(y)) {
				continue;
			}
			MUTABLE.set(x, y, z);
			if (!world.getWorldBorder().contains(MUTABLE)) {
				continue;
			}
			corrupt(world, MUTABLE, surface, random);
		}
	}

	private static void corrupt(ServerWorld world, BlockPos pos, boolean surface, Random random) {
		BlockState state = world.getBlockState(pos);
		if (!state.isIn(ModTags.CORRUPTIBLE) || state.isIn(ModTags.BLACK_HOLE_IMMUNE)) {
			return;
		}
		BlockState result;
		if (state.isIn(BlockTags.LEAVES)) {
			result = random.nextBoolean() ? Blocks.AIR.getDefaultState() : ModBlocks.COSMIC_ASH.getDefaultState();
		} else if (state.isIn(BlockTags.SAND)) {
			result = ModBlocks.COSMIC_ASH.getDefaultState();
		} else if (state.isIn(BlockTags.DIRT)) {
			result = ModBlocks.CORRUPTED_DIRT.getDefaultState();
		} else if (state.isOf(Blocks.SHORT_GRASS) || state.isOf(Blocks.TALL_GRASS)) {
			result = Blocks.AIR.getDefaultState();
		} else {
			result = random.nextFloat() < 0.02f ? ModBlocks.SINGULARITY_RESIDUE.getDefaultState() : ModBlocks.VOID_STONE.getDefaultState();
		}
		world.setBlockState(pos, result, Block.NOTIFY_LISTENERS);
		if (surface && !result.isAir()) {
			BlockPos up = pos.up();
			if (random.nextFloat() < 0.03f && world.getBlockState(up).isAir()) {
				world.setBlockState(up, ModBlocks.ANOMALOUS_CRYSTAL.getDefaultState(), Block.NOTIFY_LISTENERS);
			}
			if (random.nextFloat() < 0.1f) {
				world.spawnParticles(ModParticles.CORRUPTION_SPORE, pos.getX() + 0.5, pos.getY() + 1.1, pos.getZ() + 0.5, 3, 0.4, 0.2, 0.4, 0.01);
			}
		}
	}

	/** Reverts corrupted blocks near {@code center} (stage V white hole ability). */
	public static int cleanse(ServerWorld world, BlockPos center, int radius, int budget) {
		Random random = world.getRandom();
		int cleaned = 0;
		for (int i = 0; i < budget * 6 && cleaned < budget; i++) {
			int x = center.getX() + random.nextInt(radius * 2 + 1) - radius;
			int y = center.getY() + random.nextInt(radius + 1) - radius / 2 - 2;
			int z = center.getZ() + random.nextInt(radius * 2 + 1) - radius;
			if (world.isOutOfHeightLimit(y) || !world.isChunkLoaded(x >> 4, z >> 4)) {
				continue;
			}
			MUTABLE.set(x, y, z);
			BlockState state = world.getBlockState(MUTABLE);
			if (!state.isIn(ModTags.CORRUPTED)) {
				continue;
			}
			BlockState restored;
			if (state.isOf(ModBlocks.CORRUPTED_DIRT)) {
				restored = world.getBlockState(MUTABLE.up()).isAir() ? Blocks.GRASS_BLOCK.getDefaultState() : Blocks.DIRT.getDefaultState();
			} else if (state.isOf(ModBlocks.COSMIC_ASH)) {
				restored = Blocks.SAND.getDefaultState();
			} else if (state.isOf(ModBlocks.ANOMALOUS_CRYSTAL)) {
				restored = Blocks.AIR.getDefaultState();
			} else {
				restored = Blocks.STONE.getDefaultState();
			}
			world.setBlockState(MUTABLE, restored, Block.NOTIFY_ALL);
			world.spawnParticles(ModParticles.WHITE_SPARK, x + 0.5, y + 1.0, z + 0.5, 3, 0.3, 0.2, 0.3, 0.02);
			cleaned++;
		}
		return cleaned;
	}
}
