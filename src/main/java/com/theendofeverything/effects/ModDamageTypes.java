package com.theendofeverything.effects;

import com.theendofeverything.TheEndOfEverything;
import net.minecraft.entity.Entity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.damage.DamageType;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.world.World;

/** Data-driven damage types (see data/the_end_of_everything/damage_type). */
public final class ModDamageTypes {
	public static final RegistryKey<DamageType> BLACK_HOLE = RegistryKey.of(RegistryKeys.DAMAGE_TYPE, TheEndOfEverything.id("black_hole"));
	public static final RegistryKey<DamageType> ENERGY_PROJECTILE = RegistryKey.of(RegistryKeys.DAMAGE_TYPE, TheEndOfEverything.id("energy_projectile"));

	private ModDamageTypes() {
	}

	public static DamageSource blackHole(World world) {
		return new DamageSource(world.getRegistryManager().getOrThrow(RegistryKeys.DAMAGE_TYPE).getOrThrow(BLACK_HOLE));
	}

	public static DamageSource energyProjectile(World world, Entity projectile, Entity attacker) {
		return new DamageSource(world.getRegistryManager().getOrThrow(RegistryKeys.DAMAGE_TYPE).getOrThrow(ENERGY_PROJECTILE), projectile, attacker);
	}
}
