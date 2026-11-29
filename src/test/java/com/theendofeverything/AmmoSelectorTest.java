package com.theendofeverything;

import com.theendofeverything.items.AmmoSelector;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class AmmoSelectorTest {
	private static final String EMPTY = "";
	private static final String BOW = "white_hole_bow";

	private static int select(List<String> main, String offhand) {
		return AmmoSelector.select(main, offhand, String::isEmpty, s -> s == BOW);
	}

	private static List<String> inventory(String... stacks) {
		List<String> list = new ArrayList<>(Arrays.asList(stacks));
		while (list.size() < 36) {
			list.add(EMPTY);
		}
		return list;
	}

	@Test
	void anyItemIsAccepted() {
		assertEquals(0, select(inventory("rotten_flesh"), EMPTY));
		assertEquals(0, select(inventory("diamond_sword"), EMPTY));
		assertEquals(0, select(inventory("dirt"), EMPTY));
	}

	@Test
	void offhandPreferred() {
		assertEquals(AmmoSelector.OFFHAND, select(inventory("dirt", "cobblestone"), "apple"));
	}

	@Test
	void bowItselfIsSkipped() {
		assertEquals(1, select(inventory(BOW, "stone"), EMPTY));
		assertEquals(1, select(inventory(BOW, "stone"), BOW), "offhand bow is skipped too");
		assertEquals(AmmoSelector.NONE, select(inventory(BOW), EMPTY));
	}

	@Test
	void hotbarBeforeMainInventory() {
		List<String> inv = inventory();
		inv.set(20, "arrow");
		inv.set(4, "egg");
		assertEquals(4, select(inv, EMPTY));
		inv.set(4, EMPTY);
		assertEquals(20, select(inv, EMPTY));
	}

	@Test
	void emptyInventoryHasNoAmmo() {
		assertEquals(AmmoSelector.NONE, select(inventory(), EMPTY));
		assertEquals(AmmoSelector.NONE, select(inventory(), null));
	}
}
