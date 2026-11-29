package com.theendofeverything.blocks;

import com.theendofeverything.registry.ModParticles;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.World;

/** Glowing crystal that grows in corrupted areas; drops void essence (silk touch: itself). */
public class AnomalousCrystalBlock extends Block {
	public AnomalousCrystalBlock(Settings settings) {
		super(settings);
	}

	@Override
	public void randomDisplayTick(BlockState state, World world, BlockPos pos, Random random) {
		if (random.nextInt(5) == 0) {
			world.addParticleClient(ModParticles.GRAVITY_DISTORTION, pos.getX() + 0.5 + (random.nextDouble() - 0.5),
				pos.getY() + 0.5 + random.nextDouble(), pos.getZ() + 0.5 + (random.nextDouble() - 0.5), 0, 0.01, 0);
		}
	}
}
