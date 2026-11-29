package com.theendofeverything.registry;

import com.theendofeverything.TheEndOfEverything;
import net.minecraft.block.Block;
import net.minecraft.entity.EntityType;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.tag.TagKey;

/** Data-driven tags used by the gameplay systems. */
public final class ModTags {
	/** Blocks the black hole never consumes (bedrock, portals, the seal, ...). */
	public static final TagKey<Block> BLACK_HOLE_IMMUNE = TagKey.of(RegistryKeys.BLOCK, TheEndOfEverything.id("black_hole_immune"));
	/** Blocks that world corruption may convert. */
	public static final TagKey<Block> CORRUPTIBLE = TagKey.of(RegistryKeys.BLOCK, TheEndOfEverything.id("corruptible"));
	/** Corrupted blocks (cleansed by a stage V white hole). */
	public static final TagKey<Block> CORRUPTED = TagKey.of(RegistryKeys.BLOCK, TheEndOfEverything.id("corrupted"));
	/** Entity types that gravity ignores. */
	public static final TagKey<EntityType<?>> BLACK_HOLE_IMMUNE_ENTITIES = TagKey.of(RegistryKeys.ENTITY_TYPE, TheEndOfEverything.id("black_hole_immune"));

	private ModTags() {
	}
}
