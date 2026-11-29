package com.theendofeverything.anomalies;

import java.util.Locale;

/** Kinds of anomalies the detector can report. */
public enum AnomalyType {
	BLACK_HOLE,
	SMALL_BLACK_HOLE,
	WHITE_HOLE,
	ANCIENT_SEAL;

	public String translationKey() {
		return "anomaly.the_end_of_everything." + name().toLowerCase(Locale.ROOT);
	}

	public static AnomalyType byOrdinal(int ordinal) {
		return ordinal >= 0 && ordinal < values().length ? values()[ordinal] : null;
	}
}
