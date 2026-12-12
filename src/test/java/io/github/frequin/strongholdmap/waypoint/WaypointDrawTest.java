package io.github.frequin.strongholdmap.waypoint;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.List;
import java.util.OptionalInt;
import java.util.Set;
import java.util.SplittableRandom;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;

class WaypointDrawTest {

	private static final List<Integer> ALL_EMPTY = IntStream.range(0, 27).boxed().toList();

	@Test
	void aContainerOfTheReferenceTableGetsAWaypointAboutOneTimeInTwo() {
		int waypoints = draws(0.5, ALL_EMPTY, 1000);

		assertTrue(waypoints > 440 && waypoints < 560, "Waypoints " + waypoints);
	}

	@Test
	void aContainerOfValueOneHalfGetsAWaypointAboutOneTimeInEight() {
		int waypoints = draws(0.125, ALL_EMPTY, 1000);

		assertTrue(waypoints > 85 && waypoints < 165, "Waypoints " + waypoints);
	}

	@Test
	void aFullContainerNeverGetsAWaypoint() {
		assertEquals(0, draws(1, List.of(), 100));
	}

	@Test
	void aChanceOfZeroNeverGivesAWaypoint() {
		assertEquals(0, draws(0, ALL_EMPTY, 1000));
	}

	@Test
	void theWaypointLandsInAnyEmptySlotAndOnlyThere() {
		List<Integer> emptySlots = List.of(2, 5, 26);
		SplittableRandom random = new SplittableRandom(3);
		Set<Integer> chosen = new HashSet<>();

		for (int i = 0; i < 200; i++) {
			WaypointDraw.slot(1, () -> emptySlots, random).ifPresent(chosen::add);
		}

		assertEquals(Set.of(2, 5, 26), chosen);
	}

	private static int draws(double chance, List<Integer> emptySlots, int containers) {
		SplittableRandom random = new SplittableRandom(8);
		int waypoints = 0;
		for (int i = 0; i < containers; i++) {
			OptionalInt slot = WaypointDraw.slot(chance, () -> emptySlots, random);
			if (slot.isPresent()) {
				waypoints++;
			}
		}
		return waypoints;
	}
}
