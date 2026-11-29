package com.theendofeverything.whitehole;

/**
 * Energy/stage bookkeeping for a tamed white hole (pure Java, unit-testable).
 *
 * <p>Energy accumulates from absorbed item entities (1 per item) and hand feeding
 * (shards and void essence give a lot). Stage = highest threshold reached, I..VI.
 * After the rebirth (black hole absorbed) the white hole resets to stage I but keeps its
 * owner, see {@link #resetAfterRebirth()}.</p>
 */
public final class WhiteHoleGrowth {
	public static final int MAX_STAGE = 6;
	/** Total energy required to be at stage index i (stage = i + 1). */
	private static final int[] THRESHOLDS = {0, 64, 256, 640, 1280, 2560};

	public static final int ENERGY_PER_ITEM = 1;
	public static final int ENERGY_PER_SHARD = 48;
	public static final int ENERGY_PER_VOID_ESSENCE = 96;

	private int energy;
	private int stage = 1;

	public WhiteHoleGrowth() {
	}

	public WhiteHoleGrowth(int energy, int stage) {
		this.energy = Math.max(0, energy);
		this.stage = clampStage(Math.max(stage, stageForEnergy(this.energy)));
	}

	public static int clampStage(int stage) {
		return Math.max(1, Math.min(MAX_STAGE, stage));
	}

	/** Energy threshold for a 1-based stage. */
	public static int threshold(int stage) {
		return THRESHOLDS[clampStage(stage) - 1];
	}

	public static int stageForEnergy(int energy) {
		int result = 1;
		for (int i = 0; i < THRESHOLDS.length; i++) {
			if (energy >= THRESHOLDS[i]) {
				result = i + 1;
			}
		}
		return result;
	}

	public int energy() {
		return energy;
	}

	public int stage() {
		return stage;
	}

	public boolean isMaxStage() {
		return stage >= MAX_STAGE;
	}

	/**
	 * Adds energy.
	 *
	 * @return the number of stages gained (0 if none)
	 */
	public int addEnergy(int amount) {
		if (amount <= 0) {
			return 0;
		}
		long sum = (long) energy + amount;
		energy = (int) Math.min(Integer.MAX_VALUE / 2, sum);
		int newStage = Math.max(stage, stageForEnergy(energy));
		int gained = newStage - stage;
		stage = newStage;
		return gained;
	}

	/** Admin override: jump to a stage and set energy to its threshold. */
	public void setStage(int newStage) {
		stage = clampStage(newStage);
		energy = threshold(stage);
	}

	/** Progress (0..1) towards the next stage; 1 at max stage. */
	public float progress() {
		if (isMaxStage()) {
			return 1f;
		}
		int low = threshold(stage);
		int high = threshold(stage + 1);
		return Math.max(0f, Math.min(1f, (energy - low) / (float) (high - low)));
	}

	/** Called after the rebirth: back to stage I with no energy. */
	public void resetAfterRebirth() {
		stage = 1;
		energy = 0;
	}

	/** Scale multiplier for rendering & hitbox per stage. */
	public static float scaleForStage(int stage) {
		return 0.8f + 0.35f * (clampStage(stage) - 1);
	}

	/** Max health per stage. */
	public static double maxHealthForStage(int stage) {
		return 40.0 + 30.0 * (clampStage(stage) - 1);
	}
}
