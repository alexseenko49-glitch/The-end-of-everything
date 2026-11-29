package com.theendofeverything.blocks;

import com.theendofeverything.world.CatastropheManager;
import com.theendofeverything.world.SealManager;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.World;
import com.theendofeverything.registry.ModParticles;

/**
 * The Ancient Seal. Breaks almost instantly by hand and drops nothing; any removal in the
 * overworld (player, explosion, piston-free replacement...) starts the global countdown.
 */
public class AncientSealBlock extends Block {
	private static PlayerEntity pendingBreaker;
	private static BlockPos pendingPos;

	public AncientSealBlock(Settings settings) {
		super(settings);
	}

	@Override
	public BlockState onBreak(World world, BlockPos pos, BlockState state, PlayerEntity player) {
		pendingBreaker = player;
		pendingPos = pos.toImmutable();
		return super.onBreak(world, pos, state, player);
	}

	@Override
	protected void onStateReplaced(BlockState state, ServerWorld world, BlockPos pos, boolean moved) {
		super.onStateReplaced(state, world, pos, moved);
		if (SealManager.isSuppressed() || world.getBlockState(pos).isOf(this)) {
			return;
		}
		PlayerEntity breaker = pos.equals(pendingPos) ? pendingBreaker : null;
		pendingBreaker = null;
		pendingPos = null;
		CatastropheManager.onSealBroken(world, pos, breaker);
	}

	@Override
	public void randomDisplayTick(BlockState state, World world, BlockPos pos, Random random) {
		if (random.nextInt(3) == 0) {
			world.addParticleClient(ModParticles.VOID_PARTICLE, pos.getX() + random.nextDouble(), pos.getY() + 1.05, pos.getZ() + random.nextDouble(),
				0, 0.02, 0);
		}
	}
}
