package com.theendofeverything.blackhole;

/**
 * The five growth stages of the main black hole.
 *
 * <p>This enum is deliberately free of Minecraft classes so that the stage table can be
 * unit-tested with plain JUnit. Radii are the <em>base</em> consumption radii in blocks;
 * the effective radius is multiplied by {@code ModConfig.radiusMultiplier}.</p>
 */
public enum BlackHoleStage {
	AWAKENING(1, 3.0, 0.04, false, false, false),
	CONSUMPTION(2, 15.0, 0.08, true, true, false),
	DEVOURER(3, 50.0, 0.12, true, true, true),
	APOCALYPSE(4, 150.0, 0.16, true, true, true),
	ABSOLUTE_DEVOURER(5, 500.0, 0.22, true, true, true);

	private final int level;
	private final double baseRadius;
	private final double basePull;
	private final boolean pullsMobs;
	private final boolean consumesBlocks;
	private final boolean corruptsChunks;

	BlackHoleStage(int level, double baseRadius, double basePull, boolean pullsMobs, boolean consumesBlocks, boolean corruptsChunks) {
		this.level = level;
		this.baseRadius = baseRadius;
		this.basePull = basePull;
		this.pullsMobs = pullsMobs;
		this.consumesBlocks = consumesBlocks;
		this.corruptsChunks = corruptsChunks;
	}

	/** 1-based stage number (I..V). */
	public int level() {
		return level;
	}

	public double baseRadius() {
		return baseRadius;
	}

	/** Effective consumption radius for the given multiplier (never below 1 block). */
	public double radius(double multiplier) {
		return Math.max(1.0, baseRadius * multiplier);
	}

	/**
	 * Gravity influence radius: things are pulled well outside the consumption radius.
	 * Stage I pulls items inside 16 blocks even though it only consumes 3.
	 */
	public double pullRadius(double multiplier) {
		return Math.max(16.0, radius(multiplier) * 2.0 + 8.0);
	}

	/** Peak acceleration (blocks/tick^2) applied at the event horizon. */
	public double basePull() {
		return basePull;
	}

	public boolean pullsMobs() {
		return pullsMobs;
	}

	public boolean consumesBlocks() {
		return consumesBlocks;
	}

	/** Whether this stage spreads world corruption (stage II+ corrupts, III+ affects surrounding chunks). */
	public boolean corrupts() {
		return level >= 2;
	}

	public boolean corruptsChunks() {
		return corruptsChunks;
	}

	/** Event horizon (core) radius: entities that get this close are destroyed. */
	public double coreRadius() {
		return switch (level) {
			case 1 -> 1.5;
			case 2 -> 3.0;
			case 3 -> 6.0;
			case 4 -> 12.0;
			default -> 24.0;
		};
	}

	public boolean isFinal() {
		return this == ABSOLUTE_DEVOURER;
	}

	public BlackHoleStage next() {
		return isFinal() ? this : values()[ordinal() + 1];
	}

	/** Stage for a 1-based level, clamped to I..V. */
	public static BlackHoleStage fromLevel(int level) {
		int clamped = Math.max(1, Math.min(values().length, level));
		return values()[clamped - 1];
	}

	public String translationKey() {
		return "stage.the_end_of_everything.black_hole." + name().toLowerCase(java.util.Locale.ROOT);
	}

	/** Roman numeral for display. */
	/**
	 * Parses a stage typed by a player: a Roman numeral ({@code IV}), an Arabic number ({@code 4})
	 * or the stage name ({@code apocalypse}, {@code absolute_devourer}). Case-insensitive.
	 */
	public static java.util.Optional<BlackHoleStage> parse(String input) {
		if (input == null) {
			return java.util.Optional.empty();
		}
		String s = input.trim().toUpperCase(java.util.Locale.ROOT).replace('-', '_');
		for (BlackHoleStage stage : values()) {
			if (s.equals(stage.roman()) || s.equals(Integer.toString(stage.level)) || s.equals(stage.name())) {
				return java.util.Optional.of(stage);
			}
		}
		return java.util.Optional.empty();
	}

	public String roman() {
		return switch (level) {
			case 1 -> "I";
			case 2 -> "II";
			case 3 -> "III";
			case 4 -> "IV";
			default -> "V";
		};
	}
}
