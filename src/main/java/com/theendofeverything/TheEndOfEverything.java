package com.theendofeverything;

import com.theendofeverything.anomalies.AnomalyTracker;
import com.theendofeverything.blackhole.BlackHoleManager;
import com.theendofeverything.command.TeoeCommand;
import com.theendofeverything.config.ConfigManager;
import com.theendofeverything.networking.ModNetworking;
import com.theendofeverything.registry.ModBlocks;
import com.theendofeverything.registry.ModEntities;
import com.theendofeverything.registry.ModItemGroups;
import com.theendofeverything.registry.ModItems;
import com.theendofeverything.registry.ModParticles;
import com.theendofeverything.sounds.ModSounds;
import com.theendofeverything.world.CatastropheManager;
import com.theendofeverything.world.SealManager;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityWorldChangeEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.util.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Common entrypoint of "The End of Everything".
 *
 * <p>Registers content (blocks, items, entities, sounds, particles, payloads, commands) and hooks
 * the server-authoritative systems: {@link CatastropheManager} runs every server tick and drives
 * the seal / countdown / black hole / white hole state machine persisted in
 * {@link com.theendofeverything.data.EndState}. See docs/ARCHITECTURE.md.</p>
 */
public class TheEndOfEverything implements ModInitializer {
	public static final String MOD_ID = "the_end_of_everything";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	public static Identifier id(String path) {
		return Identifier.of(MOD_ID, path);
	}

	@Override
	public void onInitialize() {
		ConfigManager.load(FabricLoader.getInstance().getConfigDir().resolve("the_end_of_everything.json"));

		ModSounds.init();
		ModParticles.init();
		ModBlocks.init();
		ModItems.init();
		ModEntities.init();
		ModItemGroups.init();
		BlackHoleManager.init();
		ModNetworking.registerPayloads();
		TeoeCommand.init();
		AnomalyTracker.init();

		ServerLifecycleEvents.SERVER_STARTING.register(server -> {
			BlackHoleManager.resetTransient();
			AnomalyTracker.clear();
		});
		ServerLifecycleEvents.SERVER_STARTED.register(SealManager::onServerStarted);
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			BlackHoleManager.resetTransient();
			AnomalyTracker.clear();
		});
		ServerTickEvents.END_SERVER_TICK.register(CatastropheManager::tick);
		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
			ModNetworking.sendState(handler.player);
			ModNetworking.sendJournal(handler.player, false);
		});
		ServerEntityWorldChangeEvents.AFTER_PLAYER_CHANGE_WORLD.register((player, origin, destination) -> {
			ModNetworking.sendState(player);
			ModNetworking.sendJournal(player, false);
		});
		LOGGER.info("[The End of Everything] Initialized - the seal holds... for now.");
	}
}
