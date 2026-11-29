package com.theendofeverything.data;

import java.util.EnumSet;
import java.util.Locale;
import java.util.Set;

/**
 * Global catastrophe state machine.
 *
 * <pre>
 * DORMANT ──seal broken──▶ COUNTDOWN ──timer 0──▶ ACTIVE ──white hole VI arrives──▶ COLLISION
 *    ▲                                             │  ▲                                │
 *    │                                     bow HP=0│  └──white hole lost/unloaded─────┘
 *    │                                             ▼                                   ▼
 *    └──────────────── reset (admin) ───────────  SAVED ◀──────── HP 0 ──────────  ABSORBING
 * </pre>
 *
 * <p>Pure Java (no Minecraft classes) so the transitions can be unit tested.</p>
 */
public enum WorldPhase {
	DORMANT,
	COUNTDOWN,
	ACTIVE,
	COLLISION,
	ABSORBING,
	SAVED;

	/** Phases in which a main black hole exists in the world. */
	public boolean hasBlackHole() {
		return this == ACTIVE || this == COLLISION || this == ABSORBING;
	}

	/** Phases in which catastrophe side effects (consumption, cosmic events, sky tint) run. */
	public boolean isCatastrophe() {
		return hasBlackHole();
	}

	/** Whether the black hole may keep growing in this phase (frozen while absorbing). */
	public boolean blackHoleGrows() {
		return this == ACTIVE || this == COLLISION;
	}

	public Set<WorldPhase> allowedNext() {
		return switch (this) {
			case DORMANT -> EnumSet.of(COUNTDOWN);
			case COUNTDOWN -> EnumSet.of(ACTIVE, DORMANT);
			case ACTIVE -> EnumSet.of(COLLISION, ABSORBING, SAVED, DORMANT);
			case COLLISION -> EnumSet.of(ABSORBING, ACTIVE, SAVED, DORMANT);
			case ABSORBING -> EnumSet.of(SAVED, ACTIVE, DORMANT);
			case SAVED -> EnumSet.of(DORMANT, COUNTDOWN);
		};
	}

	public boolean canTransitionTo(WorldPhase next) {
		return next == this || allowedNext().contains(next);
	}

	public String translationKey() {
		return "phase.the_end_of_everything." + name().toLowerCase(Locale.ROOT);
	}

	public static WorldPhase byName(String name) {
		for (WorldPhase phase : values()) {
			if (phase.name().equalsIgnoreCase(name)) {
				return phase;
			}
		}
		return DORMANT;
	}
}
