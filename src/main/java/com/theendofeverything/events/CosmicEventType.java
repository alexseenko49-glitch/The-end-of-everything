package com.theendofeverything.events;

import java.util.Locale;

/** Random cosmic events. {@link #rare} ones may also happen while the world is calm. */
public enum CosmicEventType {
	METEOR_RAIN(false),
	GRAVITY_FLUX(false),
	BLACKOUT(false),
	STAR_FALL(true),
	VOID_WHISPERS(true);

	private final boolean rare;

	CosmicEventType(boolean rare) {
		this.rare = rare;
	}

	/** Whether this event can occur outside the catastrophe (dormant/saved worlds). */
	public boolean rare() {
		return rare;
	}

	public String translationKey() {
		return "event.the_end_of_everything." + name().toLowerCase(Locale.ROOT);
	}

	public static CosmicEventType byOrdinal(int ordinal) {
		return ordinal >= 0 && ordinal < values().length ? values()[ordinal] : null;
	}
}
