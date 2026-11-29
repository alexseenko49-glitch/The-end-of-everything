package com.theendofeverything.items;

import com.theendofeverything.config.ConfigManager;
import com.theendofeverything.data.JournalEntry;
import com.theendofeverything.entities.EnergyProjectileEntity;
import com.theendofeverything.sounds.ModSounds;
import com.theendofeverything.world.JournalManager;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.BowItem;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.stat.Stats;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.world.World;

import java.util.function.Predicate;

/**
 * White Hole Bow: drawn like a vanilla bow (BOW use action, so the item model's
 * {@code using_item}/{@code use_duration} properties work) but fires ANY item from the inventory
 * as an {@link EnergyProjectileEntity}. Ammo priority: off-hand, then hotbar, then main inventory,
 * never the bow itself. One item is consumed per shot (not in creative).
 */
public class WhiteHoleBowItem extends BowItem {
	public WhiteHoleBowItem(Settings settings) {
		super(settings);
	}

	@Override
	public Predicate<ItemStack> getProjectiles() {
		return stack -> !stack.isEmpty();
	}

	@Override
	public ActionResult use(World world, PlayerEntity user, Hand hand) {
		ItemStack bow = user.getStackInHand(hand);
		ItemStack ammo = AmmoHelper.findAmmo(user, bow);
		if (ammo.isEmpty() && !user.isInCreativeMode()) {
			if (!world.isClient()) {
				user.sendMessage(Text.translatable("message.the_end_of_everything.bow.no_ammo").formatted(Formatting.GRAY), true);
			}
			return ActionResult.FAIL;
		}
		user.setCurrentHand(hand);
		if (!world.isClient()) {
			world.playSound(null, user.getX(), user.getY(), user.getZ(), ModSounds.BOW_CHARGE, SoundCategory.PLAYERS, 0.8f, 1.0f);
			if (user instanceof ServerPlayerEntity sp) {
				JournalManager.unlock(sp, JournalEntry.BOW);
			}
		}
		return ActionResult.CONSUME;
	}

	@Override
	public boolean onStoppedUsing(ItemStack stack, World world, LivingEntity user, int remainingUseTicks) {
		if (!(user instanceof PlayerEntity player)) {
			return false;
		}
		int used = this.getMaxUseTime(stack, user) - remainingUseTicks;
		float pull = getPullProgress(used);
		if (pull < 0.1f) {
			return false;
		}
		ItemStack ammo = AmmoHelper.findAmmo(player, stack);
		boolean creative = player.isInCreativeMode();
		if (ammo.isEmpty() && !creative) {
			return false;
		}
		if (world instanceof ServerWorld serverWorld) {
			ItemStack shot = ammo.isEmpty() ? new ItemStack(com.theendofeverything.registry.ModItems.WHITE_HOLE_SHARD) : ammo.copyWithCount(1);
			if (!creative) {
				ammo.decrement(1);
			}
			shoot(serverWorld, player, shot, pull, !creative);
			stack.damage(1, player, player.getActiveHand());
			player.getItemCooldownManager().set(stack, ConfigManager.get().bowCooldownTicks);
		}
		world.playSound(null, player.getX(), player.getY(), player.getZ(), ModSounds.BOW_SHOOT, SoundCategory.PLAYERS, 1.0f,
			0.9f + pull * 0.3f);
		player.incrementStat(Stats.USED.getOrCreateStat(this));
		return true;
	}

	/** Spawns the projectile; exposed for tests. */
	public static EnergyProjectileEntity shoot(ServerWorld world, PlayerEntity player, ItemStack shot, float pull, boolean returnsItem) {
		EnergyProjectileEntity projectile = new EnergyProjectileEntity(world, player, shot);
		AmmoCategory category = AmmoCategory.of(shot);
		projectile.setVelocity(player, player.getPitch(), player.getYaw(), 0.0f, pull * 3.0f * category.speedMultiplier(), 0.5f);
		projectile.setDamageMultiplier(0.5f + pull);
		projectile.setReturnsItem(returnsItem);
		world.spawnEntity(projectile);
		return projectile;
	}
}
