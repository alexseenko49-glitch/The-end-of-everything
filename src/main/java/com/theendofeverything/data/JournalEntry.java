package com.theendofeverything.data;

import java.util.Locale;

/**
 * Anomaly Journal entries, in display order. Each is unlocked per player (server-side) and shown
 * as "???" until discovered. Titles/texts: {@code journal.the_end_of_everything.<id>.title/.text}.
 */
public enum JournalEntry {
	SEAL,
	COUNTDOWN,
	STAGE_AWAKENING,
	STAGE_CONSUMPTION,
	STAGE_DEVOURER,
	STAGE_APOCALYPSE,
	STAGE_ABSOLUTE_DEVOURER,
	CORRUPTION,
	SMALL_HOLES,
	SHARDS,
	WHITE_HOLE,
	WHITE_HOLE_STAGE_1,
	WHITE_HOLE_STAGE_2,
	WHITE_HOLE_STAGE_3,
	WHITE_HOLE_STAGE_4,
	WHITE_HOLE_STAGE_5,
	WHITE_HOLE_STAGE_6,
	BOW,
	DETECTOR,
	COSMIC_EVENTS,
	REBIRTH;

	public String id() {
		return name().toLowerCase(Locale.ROOT);
	}

	public String titleKey() {
		return "journal.the_end_of_everything." + id() + ".title";
	}

	public String textKey() {
		return "journal.the_end_of_everything." + id() + ".text";
	}

	public static JournalEntry byId(String id) {
		for (JournalEntry entry : values()) {
			if (entry.id().equals(id)) {
				return entry;
			}
		}
		return null;
	}

	/** Entry for a black hole stage level 1..5. */
	public static JournalEntry forBlackHoleStage(int level) {
		return switch (Math.max(1, Math.min(5, level))) {
			case 1 -> STAGE_AWAKENING;
			case 2 -> STAGE_CONSUMPTION;
			case 3 -> STAGE_DEVOURER;
			case 4 -> STAGE_APOCALYPSE;
			default -> STAGE_ABSOLUTE_DEVOURER;
		};
	}

	/** Entry for a white hole stage level 1..6. */
	public static JournalEntry forWhiteHoleStage(int level) {
		return values()[WHITE_HOLE_STAGE_1.ordinal() + Math.max(1, Math.min(6, level)) - 1];
	}
}
