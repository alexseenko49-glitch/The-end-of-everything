package com.theendofeverything.client.networking;

import com.theendofeverything.client.effects.ClientAnomalyEffects;
import com.theendofeverything.client.screen.AnomalyJournalScreen;
import com.theendofeverything.networking.CosmicFxPayload;
import com.theendofeverything.networking.DetectorPayload;
import com.theendofeverything.networking.JournalSyncPayload;
import com.theendofeverything.networking.WorldStatePayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

/** Registers the client receivers for all S2C payloads (handlers run on the render thread). */
public final class ClientNetworking {
	private ClientNetworking() {
	}

	public static void init() {
		ClientPlayNetworking.registerGlobalReceiver(WorldStatePayload.ID, (payload, context) -> ClientAnomalyState.update(payload));
		ClientPlayNetworking.registerGlobalReceiver(JournalSyncPayload.ID, (payload, context) -> {
			ClientAnomalyState.setUnlocked(payload.unlocked());
			if (payload.open()) {
				context.client().setScreen(new AnomalyJournalScreen());
			}
		});
		ClientPlayNetworking.registerGlobalReceiver(DetectorPayload.ID, (payload, context) -> ClientAnomalyState.setDetector(payload));
		ClientPlayNetworking.registerGlobalReceiver(CosmicFxPayload.ID, (payload, context) -> ClientAnomalyEffects.onFx(payload));
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
			ClientAnomalyState.clear();
			ClientAnomalyEffects.reset();
		});
	}
}
