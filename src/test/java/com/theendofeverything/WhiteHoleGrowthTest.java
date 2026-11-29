package com.theendofeverything;

import com.theendofeverything.whitehole.WhiteHoleGrowth;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WhiteHoleGrowthTest {
	@Test
	void thresholdsAreIncreasing() {
		for (int s = 2; s <= WhiteHoleGrowth.MAX_STAGE; s++) {
			assertTrue(WhiteHoleGrowth.threshold(s) > WhiteHoleGrowth.threshold(s - 1));
		}
		assertEquals(0, WhiteHoleGrowth.threshold(1));
	}

	@Test
	void stageForEnergy() {
		assertEquals(1, WhiteHoleGrowth.stageForEnergy(0));
		assertEquals(1, WhiteHoleGrowth.stageForEnergy(WhiteHoleGrowth.threshold(2) - 1));
		assertEquals(2, WhiteHoleGrowth.stageForEnergy(WhiteHoleGrowth.threshold(2)));
		assertEquals(6, WhiteHoleGrowth.stageForEnergy(WhiteHoleGrowth.threshold(6)));
		assertEquals(6, WhiteHoleGrowth.stageForEnergy(Integer.MAX_VALUE / 2));
	}

	@Test
	void growsThroughAllStagesAndReportsGains() {
		WhiteHoleGrowth g = new WhiteHoleGrowth();
		assertEquals(0, g.addEnergy(10));
		assertEquals(1, g.stage());
		int gained = g.addEnergy(WhiteHoleGrowth.threshold(4));
		assertEquals(3, gained);
		assertEquals(4, g.stage());
		g.addEnergy(1_000_000);
		assertTrue(g.isMaxStage());
		assertEquals(1f, g.progress());
		assertEquals(0, g.addEnergy(-5), "negative energy ignored");
	}

	@Test
	void resetAfterRebirthKeepsNothingButStageOne() {
		WhiteHoleGrowth g = new WhiteHoleGrowth();
		g.setStage(6);
		assertTrue(g.isMaxStage());
		g.resetAfterRebirth();
		assertEquals(1, g.stage());
		assertEquals(0, g.energy());
		assertFalse(g.isMaxStage());
		assertEquals(1, g.addEnergy(WhiteHoleGrowth.threshold(2)), "can grow again");
	}

	@Test
	void loadedStageNeverBelowEnergyStage() {
		WhiteHoleGrowth g = new WhiteHoleGrowth(WhiteHoleGrowth.threshold(3), 1);
		assertEquals(3, g.stage());
		WhiteHoleGrowth forced = new WhiteHoleGrowth(0, 5);
		assertEquals(5, forced.stage());
		assertTrue(WhiteHoleGrowth.scaleForStage(6) > WhiteHoleGrowth.scaleForStage(1));
	}
}
