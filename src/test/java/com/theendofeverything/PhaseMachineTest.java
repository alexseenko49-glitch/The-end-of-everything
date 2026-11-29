package com.theendofeverything;

import com.theendofeverything.data.PhaseMachine;
import com.theendofeverything.data.WorldPhase;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PhaseMachineTest {
	@Test
	void happyPathWithWhiteHole() {
		PhaseMachine m = new PhaseMachine(WorldPhase.DORMANT);
		assertTrue(m.transition(WorldPhase.COUNTDOWN));
		assertTrue(m.transition(WorldPhase.ACTIVE));
		assertTrue(m.transition(WorldPhase.COLLISION));
		assertTrue(m.transition(WorldPhase.ABSORBING));
		assertTrue(m.transition(WorldPhase.SAVED));
		assertEquals(WorldPhase.SAVED, m.phase());
	}

	@Test
	void bowKillGoesStraightToSaved() {
		PhaseMachine m = new PhaseMachine(WorldPhase.ACTIVE);
		assertTrue(m.transition(WorldPhase.SAVED));
	}

	@Test
	void illegalTransitionsRejected() {
		PhaseMachine m = new PhaseMachine(WorldPhase.DORMANT);
		assertFalse(m.transition(WorldPhase.ACTIVE), "cannot skip the countdown");
		assertFalse(m.transition(WorldPhase.SAVED));
		assertFalse(m.transition(WorldPhase.ABSORBING));
		assertEquals(WorldPhase.DORMANT, m.phase());
		assertFalse(m.transition(WorldPhase.DORMANT), "self transition is not a change");
		m.force(WorldPhase.SAVED);
		assertFalse(m.transition(WorldPhase.ACTIVE), "a saved world needs a new countdown");
		assertTrue(m.transition(WorldPhase.COUNTDOWN));
	}

	@Test
	void collisionCanAbortBackToActive() {
		PhaseMachine m = new PhaseMachine(WorldPhase.COLLISION);
		assertTrue(m.transition(WorldPhase.ACTIVE));
		m.force(WorldPhase.ABSORBING);
		assertTrue(m.transition(WorldPhase.ACTIVE));
	}

	@Test
	void phaseFlags() {
		assertFalse(WorldPhase.DORMANT.hasBlackHole());
		assertFalse(WorldPhase.COUNTDOWN.hasBlackHole());
		assertTrue(WorldPhase.ACTIVE.hasBlackHole());
		assertTrue(WorldPhase.ABSORBING.hasBlackHole());
		assertFalse(WorldPhase.ABSORBING.blackHoleGrows(), "stage frozen while absorbing");
		assertTrue(WorldPhase.COLLISION.blackHoleGrows());
		assertFalse(WorldPhase.SAVED.isCatastrophe());
		assertEquals(WorldPhase.COUNTDOWN, WorldPhase.byName("countdown"));
		assertEquals(WorldPhase.DORMANT, WorldPhase.byName("garbage"));
	}
}
