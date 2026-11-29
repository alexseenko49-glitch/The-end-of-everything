package com.theendofeverything.items;

import java.util.List;
import java.util.function.Predicate;

/**
 * Chooses which inventory stack the White Hole Bow fires (pure Java, unit-testable).
 *
 * <p>Rules: any item is valid ammo. The off-hand stack wins if it is non-empty and is not
 * the bow itself; otherwise the first non-empty stack in the main inventory (hotbar slots
 * 0-8 first, then 9..n) that is not the bow being used.</p>
 */
public final class AmmoSelector {
	/** Result index meaning "use the off-hand stack". */
	public static final int OFFHAND = -2;
	/** Result index meaning "no ammo available". */
	public static final int NONE = -1;

	private AmmoSelector() {
	}

	/**
	 * @param main     main inventory list (hotbar first, as in PlayerInventory.main)
	 * @param offhand  off-hand stack
	 * @param isEmpty  emptiness test
	 * @param isTheBow true for the bow stack being drawn (identity check recommended)
	 * @return a main-inventory index, {@link #OFFHAND} or {@link #NONE}
	 */
	public static <T> int select(List<T> main, T offhand, Predicate<T> isEmpty, Predicate<T> isTheBow) {
		if (offhand != null && !isEmpty.test(offhand) && !isTheBow.test(offhand)) {
			return OFFHAND;
		}
		for (int i = 0; i < main.size(); i++) {
			T stack = main.get(i);
			if (stack != null && !isEmpty.test(stack) && !isTheBow.test(stack)) {
				return i;
			}
		}
		return NONE;
	}
}
