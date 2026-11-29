package com.theendofeverything.gametest;

import com.theendofeverything.client.networking.ClientAnomalyState;
import com.theendofeverything.client.screen.AnomalyJournalScreen;
import com.theendofeverything.config.ConfigManager;
import com.theendofeverything.data.EndState;
import com.theendofeverything.data.WorldPhase;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.util.math.Vec3d;

/**
 * Client GameTest (run with {@code xvfb-run ./gradlew runClientGameTest}): plays through the whole
 * event in a real client and takes screenshots of every visual (countdown HUD/tint, all black hole
 * stages near and far, white hole, small hole, bow charge HUD, detector, journal, rebirth flash).
 * It validates that renderers, HUD elements, particles and client mixins work without errors.
 */
public class TeoeClientGameTest implements FabricClientGameTest {
	@Override
	public void runTest(ClientGameTestContext context) {
		try (TestSingleplayerContext game = context.worldBuilder().create()) {
			game.getClientWorld().waitForChunksRender();
			game.getServer().runCommand("gamemode creative @a");
			game.getServer().runCommand("time set 6000");
			game.getServer().runCommand("gamerule doDaylightCycle false");
			context.takeScreenshot("teoe_00_dormant");

			game.getServer().runCommand("teoe start");
			context.waitTicks(200);
			int serverLeft = game.getServer().computeOnServer(server -> EndState.get(server).countdownTicksLeft());
			int clientLeft = context.computeOnClient(client -> ClientAnomalyState.countdownLeft());
			if (Math.abs(serverLeft - clientLeft) > 40 || serverLeft > 3600 - 150) {
				throw new AssertionError("countdown not progressing/synced: server=" + serverLeft + " client=" + clientLeft);
			}
			context.takeScreenshot("teoe_01_countdown");
			game.getServer().runCommand("teoe skip");
			// keep the screenshots deterministic: no random blackout/meteor events or extra small holes
			game.getServer().runOnServer(server -> {
				ConfigManager.get().cosmicEventsEnabled = false;
				ConfigManager.get().smallHolesEnabled = false;
			});
			context.waitTicks(10);
			Vec3d hole = game.getServer().computeOnServer(server -> EndState.get(server).blackHolePos());

			lookFrom(context, game, hole, 10, 2, "teoe_02_stage1");
			game.getServer().runCommand("teoe stage 2");
			lookFrom(context, game, hole, 24, 6, "teoe_03_stage2");
			game.getServer().runCommand("teoe stage 3");
			lookFrom(context, game, hole, 70, 15, "teoe_04_stage3");
			game.getServer().runCommand("teoe stage 4");
			lookFrom(context, game, hole, 160, 25, "teoe_05_stage4");
			game.getServer().runCommand("teoe stage 5");
			lookFrom(context, game, hole, 200, 30, "teoe_06_stage5_near");
			lookFrom(context, game, hole, 1200, 60, "teoe_07_stage5_far");

			lookFrom(context, game, hole, 200, 30, null);
			game.getServer().runCommand("clear @a");
			game.getServer().runCommand("give @a the_end_of_everything:white_hole_bow");
			game.getServer().runCommand("give @a minecraft:diamond_sword");
			context.runOnClient(client -> client.player.getInventory().setSelectedSlot(0));
			context.waitTicks(5);
			context.getInput().holdKey(options -> options.useKey);
			context.waitTicks(25);
			context.takeScreenshot("teoe_08_bow_charge");
			context.getInput().releaseKey(options -> options.useKey);
			context.waitTicks(10);

			game.getServer().runCommand("clear @a");
			game.getServer().runCommand("give @a the_end_of_everything:anomaly_detector");
			context.waitTicks(30);
			context.takeScreenshot("teoe_09_detector");

			context.setScreen(AnomalyJournalScreen::new);
			context.waitTicks(5);
			context.takeScreenshot("teoe_10_journal");
			context.setScreen(() -> null);

			game.getServer().runCommand("teoe hp 0");
			context.waitTicks(12);
			context.takeScreenshot("teoe_11_rebirth_flash");
			context.waitTicks(100);
			WorldPhase phase = game.getServer().computeOnServer(server -> EndState.get(server).phase());
			if (phase != WorldPhase.SAVED) {
				throw new AssertionError("expected SAVED after rebirth, got " + phase);
			}
			context.takeScreenshot("teoe_12_saved");

			// White hole and small black hole in an untouched area of the saved world.
			game.getServer().runCommand("execute as @a run tp @s 1500 -55 1500 0 0");
			hover(game);
			context.waitTicks(20);
			game.getClientWorld().waitForChunksRender();
			game.getServer().runCommand("execute as @a at @s run summon the_end_of_everything:white_hole ~1.5 ~1 ~4");
			game.getServer().runCommand("execute as @a at @s run summon the_end_of_everything:small_black_hole ~-1.5 ~1 ~4");
			game.getServer().runCommand("execute as @a at @s run tp @s ~ ~ ~ facing ~ ~2 ~4");
			hover(game);
			context.waitTicks(40);
			context.takeScreenshot("teoe_13_white_and_small_hole");
			game.getServer().runOnServer(server -> {
				ConfigManager.get().cosmicEventsEnabled = true;
				ConfigManager.get().smallHolesEnabled = true;
			});
		}
	}

	/** Keeps the (creative) player flying so it does not fall away from the camera position. */
	private static void hover(TestSingleplayerContext game) {
		game.getServer().runOnServer(server -> server.getPlayerManager().getPlayerList().forEach(player -> {
			player.getAbilities().flying = true;
			player.setVelocity(0, 0, 0);
			player.sendAbilitiesUpdate();
		}));
	}

	private static void lookFrom(ClientGameTestContext context, TestSingleplayerContext game, Vec3d hole, double distance, double up, String shot) {
		Vec3d eye = hole.add(distance * 0.7, up, distance * 0.7);
		game.getServer().runCommand(String.format("tp @a %.1f %.1f %.1f facing %.1f %.1f %.1f", eye.x, eye.y, eye.z, hole.x, hole.y, hole.z));
		hover(game);
		context.waitTicks(60);
		if (shot != null) {
			context.takeScreenshot(shot);
		}
	}
}
