package com.theendofeverything.items;

import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;

/** Minecraft-side adapter for {@link AmmoSelector}. */
public final class AmmoHelper {
	private AmmoHelper() {
	}

	/** The stack the bow would fire (not a copy), or {@link ItemStack#EMPTY}. */
	public static ItemStack findAmmo(PlayerEntity player, ItemStack bow) {
		int index = AmmoSelector.select(player.getInventory().getMainStacks(), player.getOffHandStack(), ItemStack::isEmpty, s -> s == bow);
		if (index == AmmoSelector.OFFHAND) {
			return player.getOffHandStack();
		}
		if (index >= 0) {
			return player.getInventory().getMainStacks().get(index);
		}
		return ItemStack.EMPTY;
	}
}
