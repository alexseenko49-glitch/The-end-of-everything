package com.theendofeverything.client.networking;

import com.theendofeverything.anomalies.AnomalyType;
import com.theendofeverything.data.JournalEntry;
import com.theendofeverything.data.WorldPhase;
import com.theendofeverything.networking.DetectorPayload;
import com.theendofeverything.networking.WorldStatePayload;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.Vec3d;

import java.util.EnumSet;
import java.util.Set;

/**
 * Client-side mirror of the server's catastrophe state (from {@link WorldStatePayload}), journal
 * discoveries and the last detector reading. Read by HUD, renderers and ambient effects.
 */
public final class ClientAnomalyState {
	private static WorldStatePayload state;
	private static long receivedAtTick;
	private static final Set<JournalEntry> UNLOCKED = EnumSet.noneOf(JournalEntry.class);
	private static DetectorPayload detector;
	private static long detectorTick;
	private static long clientTicks;

	private ClientAnomalyState() {
	}

	public static void tick() {
		clientTicks++;
	}

	public static long ticks() {
		return clientTicks;
	}

	public static void update(WorldStatePayload payload) {
		state = payload;
		receivedAtTick = clientTicks;
	}

	public static void clear() {
		state = null;
		UNLOCKED.clear();
		detector = null;
	}

	public static WorldStatePayload state() {
		return state;
	}

	public static WorldPhase phase() {
		return state == null ? WorldPhase.DORMANT : WorldPhase.values()[Math.max(0, Math.min(WorldPhase.values().length - 1, state.phase()))];
	}

	/** Countdown ticks left, interpolated locally between syncs. */
	public static int countdownLeft() {
		if (state == null || phase() != WorldPhase.COUNTDOWN) {
			return 0;
		}
		return (int) Math.max(0, state.countdownLeft() - (clientTicks - receivedAtTick));
	}

	/** 0 at seal break → 1 when the black hole forms. */
	public static float countdownProgress() {
		if (state == null || phase() != WorldPhase.COUNTDOWN) {
			return 0f;
		}
		return 1f - countdownLeft() / (float) Math.max(1, state.countdownTotal());
	}

	/** Whether the main black hole exists in the dimension the client is in. */
	public static boolean blackHoleVisible() {
		MinecraftClient client = MinecraftClient.getInstance();
		return state != null && state.hasHole() && client.world != null
			&& client.world.getRegistryKey().getValue().toString().equals(state.dimension());
	}

	public static Vec3d blackHolePos() {
		return state == null ? Vec3d.ZERO : new Vec3d(state.x(), state.y(), state.z());
	}

	public static void setUnlocked(Iterable<String> ids) {
		UNLOCKED.clear();
		for (String id : ids) {
			JournalEntry entry = JournalEntry.byId(id);
			if (entry != null) {
				UNLOCKED.add(entry);
			}
		}
	}

	public static boolean isUnlocked(JournalEntry entry) {
		return UNLOCKED.contains(entry);
	}

	public static int unlockedCount() {
		return UNLOCKED.size();
	}

	public static void setDetector(DetectorPayload payload) {
		detector = payload;
		detectorTick = clientTicks;
	}

	/** Latest detector reading if fresher than 40 ticks. */
	public static DetectorPayload detector() {
		return detector != null && clientTicks - detectorTick < 40 ? detector : null;
	}

	public static AnomalyType detectorType() {
		DetectorPayload d = detector();
		return d == null ? null : AnomalyType.byOrdinal(d.type());
	}
}
