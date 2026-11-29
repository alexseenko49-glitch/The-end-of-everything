package com.theendofeverything.registry;

import com.theendofeverything.TheEndOfEverything;
import com.theendofeverything.items.AnomalyDetectorItem;
import com.theendofeverything.items.AnomalyJournalItem;
import com.theendofeverything.items.WhiteHoleBowItem;
import com.theendofeverything.items.WhiteHoleCoreItem;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.item.Item;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.util.Rarity;

import java.util.function.Function;

/** Item registration. */
public final class ModItems {
	public static final Item WHITE_HOLE_SHARD = register("white_hole_shard", Item::new,
		new Item.Settings().rarity(Rarity.EPIC).component(DataComponentTypes.ENCHANTMENT_GLINT_OVERRIDE, true));
	public static final Item WHITE_HOLE_CORE = register("white_hole_core", WhiteHoleCoreItem::new,
		new Item.Settings().rarity(Rarity.EPIC).maxCount(16).component(DataComponentTypes.ENCHANTMENT_GLINT_OVERRIDE, true));
	public static final Item VOID_ESSENCE = register("void_essence", Item::new,
		new Item.Settings().rarity(Rarity.UNCOMMON));
	public static final Item ANOMALY_DETECTOR = register("anomaly_detector", AnomalyDetectorItem::new,
		new Item.Settings().rarity(Rarity.RARE).maxCount(1));
	public static final Item ANOMALY_JOURNAL = register("anomaly_journal", AnomalyJournalItem::new,
		new Item.Settings().rarity(Rarity.RARE).maxCount(1));
	public static final Item WHITE_HOLE_BOW = register("white_hole_bow", WhiteHoleBowItem::new,
		new Item.Settings().rarity(Rarity.EPIC).maxDamage(1024).enchantable(1));

	private ModItems() {
	}

	private static Item register(String name, Function<Item.Settings, Item> factory, Item.Settings settings) {
		RegistryKey<Item> key = RegistryKey.of(RegistryKeys.ITEM, TheEndOfEverything.id(name));
		return Registry.register(Registries.ITEM, key, factory.apply(settings.registryKey(key)));
	}

	public static void init() {
	}
}
