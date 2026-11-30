package com.theendofeverything;

import com.theendofeverything.blackhole.BlackHoleStage;
import com.theendofeverything.blackhole.HitMath;
import com.theendofeverything.config.ModConfig;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BlackHoleStageTest {
	@Test
	void radiiMatchDesign() {
		assertEquals(3.0, BlackHoleStage.AWAKENING.radius(1.0));
		assertEquals(15.0, BlackHoleStage.CONSUMPTION.radius(1.0));
		assertEquals(50.0, BlackHoleStage.DEVOURER.radius(1.0));
		assertEquals(150.0, BlackHoleStage.APOCALYPSE.radius(1.0));
		assertEquals(500.0, BlackHoleStage.ABSOLUTE_DEVOURER.radius(1.0));
		assertEquals(250.0, BlackHoleStage.ABSOLUTE_DEVOURER.radius(0.5));
		assertEquals(1.0, BlackHoleStage.AWAKENING.radius(0.01), "radius never below one block");
	}

	@Test
	void stagesProgressInOrderAndStopAtFinal() {
		BlackHoleStage s = BlackHoleStage.AWAKENING;
		for (int level = 1; level <= 5; level++) {
			assertEquals(level, s.level());
			s = s.next();
		}
		assertEquals(BlackHoleStage.ABSOLUTE_DEVOURER, s);
		assertEquals(BlackHoleStage.ABSOLUTE_DEVOURER, BlackHoleStage.ABSOLUTE_DEVOURER.next());
		assertTrue(BlackHoleStage.ABSOLUTE_DEVOURER.isFinal());
	}

	@Test
	void fromLevelClamps() {
		assertEquals(BlackHoleStage.AWAKENING, BlackHoleStage.fromLevel(-3));
		assertEquals(BlackHoleStage.DEVOURER, BlackHoleStage.fromLevel(3));
		assertEquals(BlackHoleStage.ABSOLUTE_DEVOURER, BlackHoleStage.fromLevel(99));
	}

	@Test
	void stageFeatureFlags() {
		assertFalse(BlackHoleStage.AWAKENING.pullsMobs());
		assertFalse(BlackHoleStage.AWAKENING.consumesBlocks());
		assertTrue(BlackHoleStage.CONSUMPTION.pullsMobs());
		assertTrue(BlackHoleStage.CONSUMPTION.consumesBlocks());
		assertTrue(BlackHoleStage.DEVOURER.corruptsChunks());
		for (BlackHoleStage stage : BlackHoleStage.values()) {
			assertTrue(stage.pullRadius(1.0) > stage.radius(1.0), "pull reaches beyond consumption");
			assertTrue(stage.coreRadius() < stage.radius(1.0) || stage == BlackHoleStage.AWAKENING);
		}
	}

	@Test
	void stageDurationsFromConfig() {
		ModConfig config = new ModConfig();
		assertEquals(5 * 60 * 20, config.stageDurationTicks(1));
		assertEquals(10 * 60 * 20, config.stageDurationTicks(2));
		assertEquals(15 * 60 * 20, config.stageDurationTicks(3));
		assertEquals(20 * 60 * 20, config.stageDurationTicks(4));
		assertEquals(Integer.MAX_VALUE, config.stageDurationTicks(5));
		assertEquals(0, config.blocksPerTickForStage(1));
		assertEquals(24, config.blocksPerTickForStage(2));
		assertEquals(48, config.blocksPerTickForStage(5));
	}

	@Test
	void sweptSphereHit() {
		// straight through
		assertTrue(HitMath.segmentIntersectsSphere(-10, 0, 0, 10, 0, 0, 0, 0, 0, 1));
		// passes beside
		assertFalse(HitMath.segmentIntersectsSphere(-10, 2, 0, 10, 2, 0, 0, 0, 0, 1));
		// segment stops before reaching the sphere
		assertFalse(HitMath.segmentIntersectsSphere(-10, 0, 0, -5, 0, 0, 0, 0, 0, 1));
		// fast projectile tunnelling through in one tick is still detected
		assertTrue(HitMath.segmentIntersectsSphere(-50, 0.5, 0, 50, 0.5, 0, 0, 0, 0, 1));
		// degenerate segment inside
		assertTrue(HitMath.segmentIntersectsSphere(0.2, 0, 0, 0.2, 0, 0, 0, 0, 0, 1));
	}

	@Test
	void pullFallsOffWithDistance() {
		double near = HitMath.pullAcceleration(1.0, 1, 100);
		double mid = HitMath.pullAcceleration(1.0, 50, 100);
		double edge = HitMath.pullAcceleration(1.0, 99.9, 100);
		assertTrue(near > mid && mid > edge && edge > 0);
		assertEquals(0.0, HitMath.pullAcceleration(1.0, 100, 100));
		assertEquals(0.0, HitMath.pullAcceleration(1.0, 150, 100));
	}

	@Test
	void parsesRomanArabicAndNames() {
		assertEquals(BlackHoleStage.AWAKENING, BlackHoleStage.parse("I").orElseThrow());
		assertEquals(BlackHoleStage.CONSUMPTION, BlackHoleStage.parse("ii").orElseThrow());
		assertEquals(BlackHoleStage.DEVOURER, BlackHoleStage.parse("3").orElseThrow());
		assertEquals(BlackHoleStage.APOCALYPSE, BlackHoleStage.parse("IV").orElseThrow());
		assertEquals(BlackHoleStage.APOCALYPSE, BlackHoleStage.parse(" apocalypse ").orElseThrow());
		assertEquals(BlackHoleStage.ABSOLUTE_DEVOURER, BlackHoleStage.parse("V").orElseThrow());
		assertEquals(BlackHoleStage.ABSOLUTE_DEVOURER, BlackHoleStage.parse("absolute-devourer").orElseThrow());
		for (BlackHoleStage stage : BlackHoleStage.values()) {
			assertEquals(stage, BlackHoleStage.parse(stage.roman()).orElseThrow());
		}
		assertTrue(BlackHoleStage.parse("VI").isEmpty());
		assertTrue(BlackHoleStage.parse("0").isEmpty());
		assertTrue(BlackHoleStage.parse("IIII").isEmpty());
		assertTrue(BlackHoleStage.parse("").isEmpty());
		assertTrue(BlackHoleStage.parse(null).isEmpty());
	}
}
