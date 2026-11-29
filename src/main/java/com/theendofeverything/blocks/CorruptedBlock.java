package com.theendofeverything.blocks;

import com.theendofeverything.registry.ModParticles;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.World;

/** Blocks produced by world corruption; emit occasional corruption spores. */
public class CorruptedBlock extends Block {
	public CorruptedBlock(Settings settings) {
		super(settings);
	}

	@Override
	public void randomDisplayTick(BlockState state, World world, BlockPos pos, Random random) {
		if (random.nextInt(24) == 0 && world.getBlockState(pos.up()).isAir()) {
			world.addParticleClient(ModParticles.CORRUPTION_SPORE, pos.getX() + random.nextDouble(), pos.getY() + 1.02, pos.getZ() + random.nextDouble(),
				0, 0.01, 0);
		}
	}
}
