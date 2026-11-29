package com.theendofeverything;

import com.theendofeverything.config.ConfigManager;
import com.theendofeverything.config.ModConfig;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ModConfigTest {
	@Test
	void defaultsAreValid() {
		ModConfig config = new ModConfig();
		assertFalse(config.validate(), "defaults need no correction");
		assertEquals(3600, config.countdownTicks());
		assertEquals(48, config.blocksPerTick);
		assertEquals(4096, config.maxQueueSize);
		assertEquals(100, config.blackHoleMaxHp);
	}

	@Test
	void clampsOutOfRangeValues() {
		ModConfig config = new ModConfig();
		config.countdownSeconds = -5;
		config.blocksPerTick = 1_000_000;
		config.maxQueueSize = 1;
		config.radiusMultiplier = Double.NaN;
		config.tameChance = 7;
		config.stageConsumptionSpeed = new double[]{9, 9};
		assertTrue(config.validate());
		assertEquals(10, config.countdownSeconds);
		assertEquals(2048, config.blocksPerTick);
		assertEquals(64, config.maxQueueSize);
		assertEquals(0.05, config.radiusMultiplier);
		assertEquals(1.0, config.tameChance);
		assertEquals(5, config.stageConsumptionSpeed.length);
		assertEquals(4.0, config.stageConsumptionSpeed[0]);
		assertEquals(1.0, config.stageConsumptionSpeed[4]);
		assertFalse(config.validate(), "validation is idempotent");
	}

	@Test
	void writesDefaultsAndRoundTrips(@TempDir Path dir) throws Exception {
		Path file = dir.resolve("the_end_of_everything.json");
		ModConfig loaded = ConfigManager.load(file);
		assertTrue(Files.exists(file), "defaults written when missing");
		assertEquals(180, loaded.countdownSeconds);
		Files.writeString(file, "{\"countdownSeconds\": 5, \"griefingEnabled\": false}");
		ModConfig custom = ConfigManager.load(file);
		assertEquals(10, custom.countdownSeconds, "clamped on load");
		assertFalse(custom.griefingEnabled);
		assertEquals(48, custom.blocksPerTick, "missing keys keep defaults");
		assertTrue(Files.readString(file).contains("\"countdownSeconds\": 10"), "corrected file written back");
		Files.writeString(file, "{ not json");
		ModConfig broken = ConfigManager.load(file);
		assertEquals(180, broken.countdownSeconds);
		assertTrue(Files.exists(dir.resolve("the_end_of_everything.json.broken")));
	}
}
