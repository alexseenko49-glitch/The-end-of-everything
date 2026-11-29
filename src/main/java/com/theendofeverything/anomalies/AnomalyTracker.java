package com.theendofeverything.anomalies;

import com.theendofeverything.blackhole.BlackHoleManager;
import com.theendofeverything.entities.SmallBlackHoleEntity;
import com.theendofeverything.entities.WhiteHoleEntity;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.minecraft.entity.decoration.DisplayEntity;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * Tracks loaded small black holes and white holes via entity load/unload events, so the
 * spawner cap and the anomaly detector never need to scan the world.
 */
public final class AnomalyTracker {
	private static final Set<SmallBlackHoleEntity> SMALL_HOLES = new LinkedHashSet<>();
	private static final Set<WhiteHoleEntity> WHITE_HOLES = new LinkedHashSet<>();

	private AnomalyTracker() {
	}

	public static void init() {
		ServerEntityEvents.ENTITY_LOAD.register((entity, world) -> {
			if (entity instanceof SmallBlackHoleEntity small) {
				SMALL_HOLES.add(small);
			} else if (entity instanceof WhiteHoleEntity white) {
				WHITE_HOLES.add(white);
			} else if (entity instanceof DisplayEntity.BlockDisplayEntity display && display.getCommandTags().contains(BlackHoleManager.DEBRIS_TAG)
				&& !BlackHoleManager.isTrackedDebris(display)) {
				display.discard();
			}
		});
		ServerEntityEvents.ENTITY_UNLOAD.register((entity, world) -> {
			if (entity instanceof SmallBlackHoleEntity small) {
				SMALL_HOLES.remove(small);
			} else if (entity instanceof WhiteHoleEntity white) {
				WHITE_HOLES.remove(white);
			}
		});
	}

	public static void clear() {
		SMALL_HOLES.clear();
		WHITE_HOLES.clear();
	}

	public static Set<SmallBlackHoleEntity> smallHoles() {
		SMALL_HOLES.removeIf(e -> e.isRemoved());
		return Collections.unmodifiableSet(SMALL_HOLES);
	}

	public static Set<WhiteHoleEntity> whiteHoles() {
		WHITE_HOLES.removeIf(e -> e.isRemoved());
		return Collections.unmodifiableSet(WHITE_HOLES);
	}
}
