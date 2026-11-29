package com.theendofeverything.items;

import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.AttributeModifiersComponent;
import net.minecraft.component.type.EquippableComponent;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.item.BlockItem;
import net.minecraft.item.ItemStack;

/**
 * Visual/physical variant of a White Hole Bow projectile, derived from the ammo item.
 * Blocks are heavy, slow and purple; tools/weapons fast and cyan; food green; armor gold; others white.
 */
public enum AmmoCategory {
	BLOCK(0.6f, 0.045, 0xB04CFF),
	WEAPON(1.35f, 0.006, 0x3CF0FF),
	FOOD(1.0f, 0.02, 0x5CFF6A),
	ARMOR(1.0f, 0.025, 0xFFC93C),
	OTHER(1.0f, 0.015, 0xFFFFFF);

	private final float speedMultiplier;
	private final double gravity;
	private final int color;

	AmmoCategory(float speedMultiplier, double gravity, int color) {
		this.speedMultiplier = speedMultiplier;
		this.gravity = gravity;
		this.color = color;
	}

	public float speedMultiplier() {
		return speedMultiplier;
	}

	public double gravity() {
		return gravity;
	}

	/** RGB tint for renderer and trail particles. */
	public int color() {
		return color;
	}

	public static AmmoCategory of(ItemStack stack) {
		if (stack.isEmpty()) {
			return OTHER;
		}
		if (stack.getItem() instanceof BlockItem) {
			return BLOCK;
		}
		EquippableComponent equippable = stack.get(DataComponentTypes.EQUIPPABLE);
		if (equippable != null && equippable.slot().isArmorSlot()) {
			return ARMOR;
		}
		if (stack.contains(DataComponentTypes.WEAPON) || stack.contains(DataComponentTypes.TOOL) || attackDamage(stack) > 0) {
			return WEAPON;
		}
		if (stack.contains(DataComponentTypes.FOOD)) {
			return FOOD;
		}
		return OTHER;
	}

	/** Sum of the stack's attack damage attribute modifiers (0 if none). */
	public static double attackDamage(ItemStack stack) {
		AttributeModifiersComponent modifiers = stack.getOrDefault(DataComponentTypes.ATTRIBUTE_MODIFIERS, AttributeModifiersComponent.DEFAULT);
		double sum = 0;
		for (AttributeModifiersComponent.Entry entry : modifiers.modifiers()) {
			if (entry.attribute().equals(EntityAttributes.ATTACK_DAMAGE)) {
				sum += entry.modifier().value();
			}
		}
		return sum;
	}

	/**
	 * Base impact damage of an item before the draw multiplier: weapons use their attack damage
	 * attribute, blocks their hardness, everything else 4.
	 */
	public static float baseDamage(ItemStack stack) {
		AmmoCategory category = of(stack);
		return switch (category) {
			case WEAPON -> (float) Math.max(4.0, attackDamage(stack) + 1.0);
			case BLOCK -> {
				float hardness = ((BlockItem) stack.getItem()).getBlock().getHardness();
				yield hardness < 0 ? 20f : Math.min(20f, 4f + hardness * 1.5f);
			}
			case ARMOR -> 5f;
			case FOOD -> 3f;
			default -> 4f;
		};
	}
}
