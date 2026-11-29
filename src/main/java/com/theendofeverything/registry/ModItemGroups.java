package com.theendofeverything.registry;

import com.theendofeverything.TheEndOfEverything;
import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;
import net.minecraft.item.ItemGroup;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.text.Text;

/** Creative tab with every mod item. */
public final class ModItemGroups {
	public static final ItemGroup MAIN = Registry.register(Registries.ITEM_GROUP, TheEndOfEverything.id("main"),
		FabricItemGroup.builder()
			.displayName(Text.translatable("itemGroup.the_end_of_everything.main"))
			.icon(() -> new ItemStack(ModItems.WHITE_HOLE_CORE))
			.entries((context, entries) -> {
				entries.add(ModItems.WHITE_HOLE_SHARD);
				entries.add(ModItems.WHITE_HOLE_CORE);
				entries.add(ModItems.VOID_ESSENCE);
				entries.add(ModItems.WHITE_HOLE_BOW);
				entries.add(ModItems.ANOMALY_DETECTOR);
				entries.add(ModItems.ANOMALY_JOURNAL);
				entries.add(ModBlocks.ANCIENT_SEAL);
				entries.add(ModBlocks.VOID_STONE);
				entries.add(ModBlocks.CORRUPTED_DIRT);
				entries.add(ModBlocks.ANOMALOUS_CRYSTAL);
				entries.add(ModBlocks.SINGULARITY_RESIDUE);
				entries.add(ModBlocks.COSMIC_ASH);
			})
			.build());

	private ModItemGroups() {
	}

	public static void init() {
	}
}
