package com.theendofeverything.config;

/**
 * All tunables of the mod. Serialized as JSON (Gson) to {@code config/the_end_of_everything.json}.
 * Every field has a documented default and is clamped by {@link #validate()}; values outside the
 * allowed range are corrected and the corrected file is written back on load.
 *
 * <p>Plain Java: no Minecraft classes, so validation is unit-tested.</p>
 */
public final class ModConfig {
	/** Format version, bumped on incompatible changes. */
	public int configVersion = 1;

	// ---- Countdown -------------------------------------------------------------
	/** Seconds between breaking the Ancient Seal and the black hole appearing. Default 180. Range 10..3600. */
	public int countdownSeconds = 180;

	// ---- Black hole stages (minutes spent in a stage before evolving) ------------
	/** Minutes in stage I before evolving to II. Default 5. Range 0.1..1440. */
	public double stage1Minutes = 5;
	/** Minutes in stage II before evolving to III. Default 10. */
	public double stage2Minutes = 10;
	/** Minutes in stage III before evolving to IV. Default 15. */
	public double stage3Minutes = 15;
	/** Minutes in stage IV before evolving to V. Default 20. */
	public double stage4Minutes = 20;
	/** Multiplier on all stage radii (3/15/50/150/500). Default 1.0. Range 0.05..4. */
	public double radiusMultiplier = 1.0;
	/** Multiplier on gravity pull strength. Default 1.0. Range 0..5. */
	public double pullStrengthMultiplier = 1.0;
	/** Height above the seal at which the black hole forms. Default 8. Range 0..64. */
	public int blackHoleSpawnHeight = 8;
	/** Whether the black hole is allowed to destroy blocks at all. Default true. */
	public boolean griefingEnabled = true;
	/** Maximum blocks consumed per server tick. Default 48. Range 0..2048. */
	public int blocksPerTick = 48;
	/** Per-stage multiplier on blocksPerTick for stages I..V. */
	public double[] stageConsumptionSpeed = {0.0, 0.5, 1.0, 1.0, 1.0};
	/** Capacity of the pending block queue (never grows past this). Default 4096. Range 64..65536. */
	public int maxQueueSize = 4096;
	/** Maximum concurrent flying debris display entities. Default 24. Range 0..128. */
	public int maxDebris = 24;
	/** Maximum black hole HP. Default 100. Range 1..10000. */
	public int blackHoleMaxHp = 100;
	/** Players within this many blocks of the black hole see the boss bar. Default 1024. */
	public int bossBarRange = 1024;

	// ---- Corruption ------------------------------------------------------------
	/** Whether world corruption spreads around the black hole. Default true. */
	public boolean corruptionEnabled = true;
	/** Blocks corrupted per tick. Default 16. Range 0..512. */
	public int corruptionPerTick = 16;

	// ---- Small black holes -----------------------------------------------------
	/** Whether small black holes spawn. Default true. */
	public boolean smallHolesEnabled = true;
	/** Allow small holes before the seal is broken. Default true. */
	public boolean smallHolesBeforeEvent = true;
	/** Max concurrent small black holes per world. Default 6. Range 0..64. */
	public int smallHolesMax = 6;
	/** Ticks between spawn attempts. Default 1200 (1 min). Range 20..72000. */
	public int smallHolesIntervalTicks = 1200;
	/** Chance per attempt (0..1) when no catastrophe is active. Default 0.35. */
	public double smallHolesChance = 0.35;
	/** Chance per attempt (0..1) while the black hole is active. Default 0.8. */
	public double smallHolesChanceCatastrophe = 0.8;
	/** Ticks a small hole lives before collapsing. Default 12000 (10 min). */
	public int smallHoleLifetimeTicks = 12000;

	// ---- Cosmic events ---------------------------------------------------------
	/** Whether cosmic events happen. Default true. */
	public boolean cosmicEventsEnabled = true;
	/** Average ticks between cosmic events while the black hole is active. Default 1800. */
	public int cosmicEventIntervalTicks = 1800;
	/** Average ticks between rare cosmic events while dormant/saved. Default 36000. */
	public int cosmicEventDormantIntervalTicks = 36000;

	// ---- White hole ------------------------------------------------------------
	/** Range in blocks in which a stage VI white hole detects the main black hole. Default 1024. */
	public int whiteHoleDetectionRange = 1024;
	/** Ticks per HP drained while absorbing. Default 10. Range 1..1200. */
	public int absorbTicksPerHp = 10;
	/** Chance (0..1) that feeding a shard tames the white hole. Default 0.3333. */
	public double tameChance = 1.0 / 3.0;

	// ---- Bow & detector --------------------------------------------------------
	/** Cooldown (ticks) after shooting the White Hole Bow. Default 10. Range 0..200. */
	public int bowCooldownTicks = 10;
	/** Anomaly detector scan range in blocks. Default 4096. Range 16..30000. */
	public int detectorRange = 4096;
	/** Cooldown (ticks) of the detector's active scan. Default 40. */
	public int detectorCooldownTicks = 40;

	// ---- Client ----------------------------------------------------------------
	/** Multiplier on client-side ambient particles. Default 1.0. Range 0..4. */
	public double clientParticleMultiplier = 1.0;
	/** Hard cap of mod particles spawned per client tick. Default 64. Range 0..1024. */
	public int clientMaxParticlesPerTick = 64;
	/** Distance in blocks up to which the main black hole is drawn. Default 4096. Range 64..16384. */
	public int blackHoleRenderDistance = 4096;
	/** Enable camera shake / screen wobble near anomalies. Default true. */
	public boolean screenEffects = true;

	/** Clamps every value into its documented range. @return true if something was changed */
	public boolean validate() {
		ModConfig before = copy();
		countdownSeconds = clamp(countdownSeconds, 10, 3600);
		stage1Minutes = clamp(stage1Minutes, 0.1, 1440);
		stage2Minutes = clamp(stage2Minutes, 0.1, 1440);
		stage3Minutes = clamp(stage3Minutes, 0.1, 1440);
		stage4Minutes = clamp(stage4Minutes, 0.1, 1440);
		radiusMultiplier = clamp(radiusMultiplier, 0.05, 4.0);
		pullStrengthMultiplier = clamp(pullStrengthMultiplier, 0.0, 5.0);
		blackHoleSpawnHeight = clamp(blackHoleSpawnHeight, 0, 64);
		blocksPerTick = clamp(blocksPerTick, 0, 2048);
		if (stageConsumptionSpeed == null || stageConsumptionSpeed.length != 5) {
			double[] fixed = {0.0, 0.5, 1.0, 1.0, 1.0};
			if (stageConsumptionSpeed != null) {
				System.arraycopy(stageConsumptionSpeed, 0, fixed, 0, Math.min(5, stageConsumptionSpeed.length));
			}
			stageConsumptionSpeed = fixed;
		}
		for (int i = 0; i < stageConsumptionSpeed.length; i++) {
			stageConsumptionSpeed[i] = clamp(stageConsumptionSpeed[i], 0.0, 4.0);
		}
		maxQueueSize = clamp(maxQueueSize, 64, 65536);
		maxDebris = clamp(maxDebris, 0, 128);
		blackHoleMaxHp = clamp(blackHoleMaxHp, 1, 10000);
		bossBarRange = clamp(bossBarRange, 16, 30000);
		corruptionPerTick = clamp(corruptionPerTick, 0, 512);
		smallHolesMax = clamp(smallHolesMax, 0, 64);
		smallHolesIntervalTicks = clamp(smallHolesIntervalTicks, 20, 72000);
		smallHolesChance = clamp(smallHolesChance, 0.0, 1.0);
		smallHolesChanceCatastrophe = clamp(smallHolesChanceCatastrophe, 0.0, 1.0);
		smallHoleLifetimeTicks = clamp(smallHoleLifetimeTicks, 200, 720000);
		cosmicEventIntervalTicks = clamp(cosmicEventIntervalTicks, 100, 720000);
		cosmicEventDormantIntervalTicks = clamp(cosmicEventDormantIntervalTicks, 1000, 7200000);
		whiteHoleDetectionRange = clamp(whiteHoleDetectionRange, 16, 30000);
		absorbTicksPerHp = clamp(absorbTicksPerHp, 1, 1200);
		tameChance = clamp(tameChance, 0.0, 1.0);
		bowCooldownTicks = clamp(bowCooldownTicks, 0, 200);
		detectorRange = clamp(detectorRange, 16, 30000);
		detectorCooldownTicks = clamp(detectorCooldownTicks, 0, 1200);
		clientParticleMultiplier = clamp(clientParticleMultiplier, 0.0, 4.0);
		clientMaxParticlesPerTick = clamp(clientMaxParticlesPerTick, 0, 1024);
		blackHoleRenderDistance = clamp(blackHoleRenderDistance, 64, 16384);
		return !before.sameAs(this);
	}

	public int countdownTicks() {
		return countdownSeconds * 20;
	}

	/** Ticks spent in a stage (1..4) before evolving; stage 5 never evolves. */
	public int stageDurationTicks(int stageLevel) {
		double minutes = switch (stageLevel) {
			case 1 -> stage1Minutes;
			case 2 -> stage2Minutes;
			case 3 -> stage3Minutes;
			case 4 -> stage4Minutes;
			default -> -1;
		};
		return minutes < 0 ? Integer.MAX_VALUE : (int) Math.max(1, Math.round(minutes * 60 * 20));
	}

	/** Blocks consumed per tick in the given stage (1..5). */
	public int blocksPerTickForStage(int stageLevel) {
		int idx = Math.max(0, Math.min(4, stageLevel - 1));
		return (int) Math.round(blocksPerTick * stageConsumptionSpeed[idx]);
	}

	public ModConfig copy() {
		ModConfig c = new ModConfig();
		c.configVersion = configVersion;
		c.countdownSeconds = countdownSeconds;
		c.stage1Minutes = stage1Minutes;
		c.stage2Minutes = stage2Minutes;
		c.stage3Minutes = stage3Minutes;
		c.stage4Minutes = stage4Minutes;
		c.radiusMultiplier = radiusMultiplier;
		c.pullStrengthMultiplier = pullStrengthMultiplier;
		c.blackHoleSpawnHeight = blackHoleSpawnHeight;
		c.griefingEnabled = griefingEnabled;
		c.blocksPerTick = blocksPerTick;
		c.stageConsumptionSpeed = stageConsumptionSpeed == null ? null : stageConsumptionSpeed.clone();
		c.maxQueueSize = maxQueueSize;
		c.maxDebris = maxDebris;
		c.blackHoleMaxHp = blackHoleMaxHp;
		c.bossBarRange = bossBarRange;
		c.corruptionEnabled = corruptionEnabled;
		c.corruptionPerTick = corruptionPerTick;
		c.smallHolesEnabled = smallHolesEnabled;
		c.smallHolesBeforeEvent = smallHolesBeforeEvent;
		c.smallHolesMax = smallHolesMax;
		c.smallHolesIntervalTicks = smallHolesIntervalTicks;
		c.smallHolesChance = smallHolesChance;
		c.smallHolesChanceCatastrophe = smallHolesChanceCatastrophe;
		c.smallHoleLifetimeTicks = smallHoleLifetimeTicks;
		c.cosmicEventsEnabled = cosmicEventsEnabled;
		c.cosmicEventIntervalTicks = cosmicEventIntervalTicks;
		c.cosmicEventDormantIntervalTicks = cosmicEventDormantIntervalTicks;
		c.whiteHoleDetectionRange = whiteHoleDetectionRange;
		c.absorbTicksPerHp = absorbTicksPerHp;
		c.tameChance = tameChance;
		c.bowCooldownTicks = bowCooldownTicks;
		c.detectorRange = detectorRange;
		c.detectorCooldownTicks = detectorCooldownTicks;
		c.clientParticleMultiplier = clientParticleMultiplier;
		c.clientMaxParticlesPerTick = clientMaxParticlesPerTick;
		c.blackHoleRenderDistance = blackHoleRenderDistance;
		c.screenEffects = screenEffects;
		return c;
	}

	private boolean sameAs(ModConfig o) {
		return countdownSeconds == o.countdownSeconds && stage1Minutes == o.stage1Minutes
			&& stage2Minutes == o.stage2Minutes && stage3Minutes == o.stage3Minutes && stage4Minutes == o.stage4Minutes
			&& radiusMultiplier == o.radiusMultiplier && pullStrengthMultiplier == o.pullStrengthMultiplier
			&& blackHoleSpawnHeight == o.blackHoleSpawnHeight && blocksPerTick == o.blocksPerTick
			&& java.util.Arrays.equals(stageConsumptionSpeed, o.stageConsumptionSpeed)
			&& maxQueueSize == o.maxQueueSize && maxDebris == o.maxDebris && blackHoleMaxHp == o.blackHoleMaxHp
			&& bossBarRange == o.bossBarRange && corruptionPerTick == o.corruptionPerTick
			&& smallHolesMax == o.smallHolesMax && smallHolesIntervalTicks == o.smallHolesIntervalTicks
			&& smallHolesChance == o.smallHolesChance && smallHolesChanceCatastrophe == o.smallHolesChanceCatastrophe
			&& smallHoleLifetimeTicks == o.smallHoleLifetimeTicks && cosmicEventIntervalTicks == o.cosmicEventIntervalTicks
			&& cosmicEventDormantIntervalTicks == o.cosmicEventDormantIntervalTicks
			&& whiteHoleDetectionRange == o.whiteHoleDetectionRange && absorbTicksPerHp == o.absorbTicksPerHp
			&& tameChance == o.tameChance && bowCooldownTicks == o.bowCooldownTicks && detectorRange == o.detectorRange
			&& detectorCooldownTicks == o.detectorCooldownTicks && clientParticleMultiplier == o.clientParticleMultiplier
			&& clientMaxParticlesPerTick == o.clientMaxParticlesPerTick && blackHoleRenderDistance == o.blackHoleRenderDistance;
	}

	static int clamp(int v, int min, int max) {
		return Math.max(min, Math.min(max, v));
	}

	static double clamp(double v, double min, double max) {
		if (Double.isNaN(v)) {
			return min;
		}
		return Math.max(min, Math.min(max, v));
	}
}
