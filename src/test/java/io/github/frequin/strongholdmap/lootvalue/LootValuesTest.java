package io.github.frequin.strongholdmap.lootvalue;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.Test;

class LootValuesTest {

	private static final LootValueSettings SETTINGS = new LootValueSettings("test:ref", 0.5, 2, Map.of(), 0.15, 0.5, 1);

	@Test
	void computedValueIsPointsOverReferencePointsCappedAtOne() {
		LootValues values = LootValues.compute(SETTINGS, Map.of("test:ref", 10.0, "test:half", 5.0, "test:rich", 30.0, "test:poor", 0.0));

		assertEquals(1, values.effectiveValue("test:ref"));
		assertEquals(0.5, values.effectiveValue("test:half"));
		assertEquals(1, values.effectiveValue("test:rich"));
		assertEquals(0, values.effectiveValue("test:poor"));
		assertEquals(0, values.effectiveValue("test:unknown"));
		assertEquals(10, values.referencePoints());
		assertTrue(values.warning().isEmpty());
	}

	@Test
	void chanceFollowsMaxChanceAndExponent() {
		LootValues values = LootValues.compute(SETTINGS, Map.of("test:ref", 10.0, "test:half", 5.0, "test:tenth", 1.0));

		assertEquals(0.5, values.chance("test:ref"), 1e-12);
		assertEquals(0.125, values.chance("test:half"), 1e-12);
		assertEquals(0.005, values.chance("test:tenth"), 1e-12);
	}

	@Test
	void everythingIsZeroWithAWarningWhenTheReferenceIsMissingOrWorthNothing() {
		LootValues missing = LootValues.compute(SETTINGS, Map.of("test:rich", 30.0));
		LootValues worthless = LootValues.compute(SETTINGS, Map.of("test:ref", 0.0, "test:rich", 30.0));

		assertEquals(0, missing.effectiveValue("test:rich"));
		assertTrue(missing.warning().isPresent());
		assertEquals(0, worthless.effectiveValue("test:rich"));
		assertTrue(worthless.warning().isPresent());
	}

	@Test
	void auditListsTablesByDecreasingValueThenEndsWithTheReference() {
		LootValues values = LootValues.compute(SETTINGS, Map.of(
				"test:ref", 10.0, "test:b", 2.5, "test:a", 2.5, "other:rich", 8.0, "test:poor", 0.0));

		assertEquals(List.of(
				"table points computed imposed chance",
				"test:ref 10.00 1.000 - 0.5000",
				"test:a 2.50 0.250 - 0.0313",
				"test:b 2.50 0.250 - 0.0313",
				"test:poor 0.00 0.000 - 0.0000",
				"reference table: test:ref (10.00 points)"), values.audit(Optional.of("test")));
		assertEquals(7, values.audit(Optional.empty()).size());
		assertEquals(4, values.rows(Optional.of("test")).size());
		assertEquals(5, values.rows(Optional.empty()).size());
		assertEquals("other:rich 8.00 0.800 - 0.3200", values.audit(Optional.empty()).get(2));
	}

	@Test
	void auditSaysWhenTheReferenceIsMissing() {
		List<String> lines = LootValues.compute(SETTINGS, Map.of("test:a", 1.0)).audit(Optional.empty());

		assertEquals("reference table: test:ref (missing, every computed value is 0)", lines.getLast());
	}
}
