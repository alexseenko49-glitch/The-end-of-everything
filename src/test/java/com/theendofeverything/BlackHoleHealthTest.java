package com.theendofeverything;

import com.theendofeverything.blackhole.BlackHoleHealth;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BlackHoleHealthTest {
	@Test
	void bowHitRemovesExactlyOne() {
		BlackHoleHealth h = new BlackHoleHealth(100);
		assertFalse(h.damage(1));
		assertEquals(99, h.hp());
	}

	@Test
	void neverBelowZeroAndRebirthOnce() {
		BlackHoleHealth h = new BlackHoleHealth(100);
		int rebirths = 0;
		for (int i = 0; i < 250; i++) {
			if (h.damage(1)) {
				rebirths++;
			}
			assertTrue(h.hp() >= 0);
		}
		assertEquals(0, h.hp());
		assertEquals(1, rebirths, "rebirth triggers exactly once");
		assertTrue(h.isDefeated());
		assertFalse(h.damage(50));
	}

	@Test
	void overkillStillTriggersOnce() {
		BlackHoleHealth h = new BlackHoleHealth(100, 3, false);
		assertTrue(h.damage(10));
		assertEquals(0, h.hp());
		assertFalse(h.damage(1));
	}

	@Test
	void ignoresNonPositiveDamageAndClampsLoad() {
		BlackHoleHealth h = new BlackHoleHealth(100, 500, false);
		assertEquals(100, h.hp());
		assertFalse(h.damage(0));
		assertFalse(h.damage(-4));
		assertEquals(100, h.hp());
		assertEquals(1f, h.fraction());
	}

	@Test
	void adminSetAndReset() {
		BlackHoleHealth h = new BlackHoleHealth(100);
		assertFalse(h.set(40));
		assertEquals(40, h.hp());
		assertTrue(h.set(0));
		assertTrue(h.isDefeated());
		h.reset();
		assertEquals(100, h.hp());
		assertFalse(h.isDefeated());
	}
}
