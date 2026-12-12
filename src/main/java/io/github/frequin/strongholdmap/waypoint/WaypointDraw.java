package io.github.frequin.strongholdmap.waypoint;

import java.util.List;
import java.util.OptionalInt;
import java.util.function.Supplier;
import java.util.random.RandomGenerator;

/** Waypoint draw for a container that generates its loot. */
public final class WaypointDraw {

	private WaypointDraw() {
	}

	/**
	 * One draw with {@code chance}; on success, a random empty slot. Empty if the draw fails or if there
	 * is no empty slot. Empty slots are only requested on success.
	 */
	public static OptionalInt slot(double chance, Supplier<List<Integer>> emptySlots, RandomGenerator random) {
		if (random.nextDouble() >= chance) {
			return OptionalInt.empty();
		}
		List<Integer> slots = emptySlots.get();
		if (slots.isEmpty()) {
			return OptionalInt.empty();
		}
		return OptionalInt.of(slots.get(random.nextInt(slots.size())));
	}
}
