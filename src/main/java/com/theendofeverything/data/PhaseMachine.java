package com.theendofeverything.data;

/**
 * Small guard around {@link WorldPhase} transitions. Holds the current phase and rejects
 * illegal transitions, so that bugs (e.g. rebirth firing twice) cannot corrupt the state.
 */
public final class PhaseMachine {
	private WorldPhase phase;

	public PhaseMachine(WorldPhase initial) {
		this.phase = initial == null ? WorldPhase.DORMANT : initial;
	}

	public WorldPhase phase() {
		return phase;
	}

	/**
	 * Attempts a transition.
	 *
	 * @return true if the phase changed
	 */
	public boolean transition(WorldPhase next) {
		if (next == phase || !phase.canTransitionTo(next)) {
			return false;
		}
		phase = next;
		return true;
	}

	/** Administrative override (used by /teoe reset and when loading saved data). */
	public void force(WorldPhase next) {
		phase = next == null ? WorldPhase.DORMANT : next;
	}
}
