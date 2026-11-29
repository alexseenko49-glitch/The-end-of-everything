package com.theendofeverything.items;

import com.theendofeverything.data.JournalEntry;
import com.theendofeverything.entities.WhiteHoleEntity;
import com.theendofeverything.registry.ModEntities;
import com.theendofeverything.registry.ModParticles;
import com.theendofeverything.sounds.ModSounds;
import com.theendofeverything.world.JournalManager;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemUsageContext;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/** Right-click (block or air) summons a stage I White Hole and consumes the core. */
public class WhiteHoleCoreItem extends Item {
	public WhiteHoleCoreItem(Settings settings) {
		super(settings);
	}

	@Override
	public ActionResult useOnBlock(ItemUsageContext context) {
		Vec3d pos = Vec3d.ofCenter(context.getBlockPos().offset(context.getSide())).add(0, 0.5, 0);
		return summon(context.getWorld(), context.getPlayer(), context.getStack(), pos);
	}

	@Override
	public ActionResult use(World world, PlayerEntity user, Hand hand) {
		Vec3d pos = user.getEyePos().add(user.getRotationVector().multiply(2.5));
		return summon(world, user, user.getStackInHand(hand), pos);
	}

	private ActionResult summon(World world, PlayerEntity user, ItemStack stack, Vec3d pos) {
		if (!(world instanceof ServerWorld serverWorld)) {
			return ActionResult.SUCCESS;
		}
		WhiteHoleEntity whiteHole = ModEntities.WHITE_HOLE.create(serverWorld, SpawnReason.SPAWN_ITEM_USE);
		if (whiteHole == null) {
			return ActionResult.FAIL;
		}
		whiteHole.refreshPositionAndAngles(pos.x, pos.y, pos.z, user == null ? 0 : user.getYaw(), 0);
		serverWorld.spawnEntity(whiteHole);
		serverWorld.playSound(null, pos.x, pos.y, pos.z, ModSounds.WHITE_HOLE_EVOLVE, SoundCategory.NEUTRAL, 1.5f, 1.2f);
		serverWorld.spawnParticles(ModParticles.COSMIC_FLASH, pos.x, pos.y + 0.4, pos.z, 1, 0, 0, 0, 0);
		serverWorld.spawnParticles(ModParticles.WHITE_SPARK, pos.x, pos.y + 0.4, pos.z, 40, 0.5, 0.5, 0.5, 0.2);
		if (user != null) {
			stack.decrementUnlessCreative(1, user);
			user.sendMessage(Text.translatable("message.the_end_of_everything.white_hole.summoned").formatted(Formatting.AQUA), false);
			if (user instanceof ServerPlayerEntity sp) {
				JournalManager.unlock(sp, JournalEntry.WHITE_HOLE);
			}
		}
		return ActionResult.SUCCESS;
	}
}
