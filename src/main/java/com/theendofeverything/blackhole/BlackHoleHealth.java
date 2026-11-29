package com.theendofeverything.blackhole;

/**
 * Health bookkeeping of the main black hole. HP is an integer in [0, max]; it can only be
 * lowered (bow hits, white hole absorption). {@link #damage(int)} reports the transition to
 * zero exactly once so the rebirth sequence cannot fire twice.
 */
public final class BlackHoleHealth {
	public static final int DEFAULT_MAX = 100;

	private final int max;
	private int hp;
	private boolean defeated;

	public BlackHoleHealth(int max) {
		this(max, max, false);
	}

	public BlackHoleHealth(int max, int hp, boolean defeated) {
		this.max = Math.max(1, max);
		this.hp = Math.max(0, Math.min(this.max, hp));
		this.defeated = defeated;
	}

	public int hp() {
		return hp;
	}

	public int max() {
		return max;
	}

	public boolean isDefeated() {
		return defeated;
	}

	public float fraction() {
		return hp / (float) max;
	}

	/**
	 * Removes {@code amount} HP (negative amounts are ignored).
	 *
	 * @return true exactly once: on the call that brings HP to zero
	 */
	public boolean damage(int amount) {
		if (defeated || amount <= 0) {
			return false;
		}
		hp = Math.max(0, hp - amount);
		if (hp == 0) {
			defeated = true;
			return true;
		}
		return false;
	}

	/** Admin override (command). Setting 0 counts as a defeat if not already defeated. */
	public boolean set(int value) {
		int clamped = Math.max(0, Math.min(max, value));
		if (clamped == 0) {
			return damage(hp);
		}
		hp = clamped;
		defeated = false;
		return false;
	}

	public void reset() {
		hp = max;
		defeated = false;
	}
}
