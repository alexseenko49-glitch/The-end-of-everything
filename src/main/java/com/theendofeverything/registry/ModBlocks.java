package com.theendofeverything.registry;

import com.theendofeverything.TheEndOfEverything;
import com.theendofeverything.blocks.AncientSealBlock;
import com.theendofeverything.blocks.AnomalousCrystalBlock;
import com.theendofeverything.blocks.CorruptedBlock;
import net.minecraft.block.AbstractBlock;
import net.minecraft.block.Block;
import net.minecraft.block.MapColor;
import net.minecraft.block.piston.PistonBehavior;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.sound.BlockSoundGroup;
import net.minecraft.util.Rarity;

import java.util.function.Function;

/** Block + BlockItem registration (1.21.2+: the registry key must be set on the settings). */
public final class ModBlocks {
	public static final Block ANCIENT_SEAL = register("ancient_seal", AncientSealBlock::new,
		AbstractBlock.Settings.create().mapColor(MapColor.PURPLE).strength(0.3f, 3600000f).sounds(BlockSoundGroup.AMETHYST_BLOCK)
			.luminance(state -> 7).pistonBehavior(PistonBehavior.BLOCK).dropsNothing(), Rarity.EPIC);
	public static final Block VOID_STONE = register("void_stone", CorruptedBlock::new,
		AbstractBlock.Settings.create().mapColor(MapColor.BLACK).requiresTool().strength(2.0f, 6.0f).sounds(BlockSoundGroup.DEEPSLATE), Rarity.COMMON);
	public static final Block CORRUPTED_DIRT = register("corrupted_dirt", CorruptedBlock::new,
		AbstractBlock.Settings.create().mapColor(MapColor.PURPLE).strength(0.6f).sounds(BlockSoundGroup.ROOTED_DIRT), Rarity.COMMON);
	public static final Block ANOMALOUS_CRYSTAL = register("anomalous_crystal", AnomalousCrystalBlock::new,
		AbstractBlock.Settings.create().mapColor(MapColor.MAGENTA).requiresTool().strength(1.5f, 3.0f).sounds(BlockSoundGroup.AMETHYST_CLUSTER)
			.luminance(state -> 10), Rarity.UNCOMMON);
	public static final Block SINGULARITY_RESIDUE = register("singularity_residue", CorruptedBlock::new,
		AbstractBlock.Settings.create().mapColor(MapColor.BLACK).requiresTool().strength(5.0f, 1200f).sounds(BlockSoundGroup.NETHERITE)
			.luminance(state -> 3), Rarity.RARE);
	public static final Block COSMIC_ASH = register("cosmic_ash", CorruptedBlock::new,
		AbstractBlock.Settings.create().mapColor(MapColor.GRAY).strength(0.5f).sounds(BlockSoundGroup.SAND), Rarity.COMMON);

	private ModBlocks() {
	}

	private static Block register(String name, Function<AbstractBlock.Settings, Block> factory, AbstractBlock.Settings settings, Rarity rarity) {
		RegistryKey<Block> key = RegistryKey.of(RegistryKeys.BLOCK, TheEndOfEverything.id(name));
		Block block = factory.apply(settings.registryKey(key));
		Registry.register(Registries.BLOCK, key, block);
		RegistryKey<Item> itemKey = RegistryKey.of(RegistryKeys.ITEM, TheEndOfEverything.id(name));
		Item item = new BlockItem(block, new Item.Settings().registryKey(itemKey).useBlockPrefixedTranslationKey().rarity(rarity));
		Registry.register(Registries.ITEM, itemKey, item);
		return block;
	}

	public static void init() {
	}
}
