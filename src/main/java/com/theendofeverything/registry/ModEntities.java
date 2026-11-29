package com.theendofeverything.registry;

import com.theendofeverything.TheEndOfEverything;
import com.theendofeverything.entities.BlackHoleEntity;
import com.theendofeverything.entities.CosmicFragmentEntity;
import com.theendofeverything.entities.EnergyProjectileEntity;
import com.theendofeverything.entities.SmallBlackHoleEntity;
import com.theendofeverything.entities.WhiteHoleEntity;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;

/** Entity type registration. */
public final class ModEntities {
	public static final EntityType<BlackHoleEntity> BLACK_HOLE = register("black_hole",
		EntityType.Builder.<BlackHoleEntity>create(BlackHoleEntity::new, SpawnGroup.MISC)
			.dimensions(1.0f, 1.0f).makeFireImmune().maxTrackingRange(32).trackingTickInterval(20).disableSummon());
	public static final EntityType<SmallBlackHoleEntity> SMALL_BLACK_HOLE = register("small_black_hole",
		EntityType.Builder.<SmallBlackHoleEntity>create(SmallBlackHoleEntity::new, SpawnGroup.MISC)
			.dimensions(0.9f, 0.9f).makeFireImmune().maxTrackingRange(10).trackingTickInterval(2));
	public static final EntityType<WhiteHoleEntity> WHITE_HOLE = register("white_hole",
		EntityType.Builder.<WhiteHoleEntity>create(WhiteHoleEntity::new, SpawnGroup.MISC)
			.dimensions(0.8f, 0.8f).makeFireImmune().maxTrackingRange(16).trackingTickInterval(1));
	public static final EntityType<EnergyProjectileEntity> ENERGY_PROJECTILE = register("energy_projectile",
		EntityType.Builder.<EnergyProjectileEntity>create(EnergyProjectileEntity::new, SpawnGroup.MISC)
			.dimensions(0.4f, 0.4f).maxTrackingRange(8).trackingTickInterval(1).dropsNothing());
	public static final EntityType<CosmicFragmentEntity> COSMIC_FRAGMENT = register("cosmic_fragment",
		EntityType.Builder.<CosmicFragmentEntity>create(CosmicFragmentEntity::new, SpawnGroup.MISC)
			.dimensions(0.6f, 0.6f).makeFireImmune().maxTrackingRange(10).trackingTickInterval(2).dropsNothing());

	private ModEntities() {
	}

	private static <T extends Entity> EntityType<T> register(String name, EntityType.Builder<T> builder) {
		RegistryKey<EntityType<?>> key = RegistryKey.of(RegistryKeys.ENTITY_TYPE, TheEndOfEverything.id(name));
		return Registry.register(Registries.ENTITY_TYPE, key, builder.build(key));
	}

	public static void init() {
		FabricDefaultAttributeRegistry.register(SMALL_BLACK_HOLE, SmallBlackHoleEntity.createAttributes());
		FabricDefaultAttributeRegistry.register(WHITE_HOLE, WhiteHoleEntity.createAttributes());
	}
}
