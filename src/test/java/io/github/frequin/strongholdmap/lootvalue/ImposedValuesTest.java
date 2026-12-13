package io.github.frequin.strongholdmap.lootvalue;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

class ImposedValuesTest {

	/** Conditions that must not be evaluated: none of these files has any. */
	private static final ImposedValues.LoadConditions NO_CONDITIONS = conditions -> {
		throw new AssertionError("unexpected load conditions " + conditions);
	};

	/** Conditions {@code {"condition": "test:true"}} and {@code {"condition": "test:false"}}; anything else is malformed. */
	private static final ImposedValues.LoadConditions TEST_CONDITIONS = conditions -> switch (
			conditions.getAsJsonObject().get("condition").getAsString()) {
		case "test:true" -> true;
		case "test:false" -> false;
		default -> throw new IllegalArgumentException("unknown condition");
	};

	@Test
	void aFileUnderLootValueImposesTheValueOfTheTableAtTheSamePath() {
		List<String> warnings = new ArrayList<>();

		Map<String, Double> imposed = ImposedValues.read(Map.of(
				"minecraft:loot_value/chests/buried_treasure.json", "{ \"value\": 0.5 }",
				"mymod:loot_value/tower/top.json", "{\"value\": 1}"), NO_CONDITIONS, warnings::add);

		assertEquals(Map.of("minecraft:chests/buried_treasure", 0.5, "mymod:tower/top", 1.0), imposed);
		assertTrue(warnings.isEmpty(), warnings.toString());
	}

	@Test
	void aValueOutsideZeroToOneIsBroughtBackToTheNearestBoundWithAWarning() {
		List<String> warnings = new ArrayList<>();

		Map<String, Double> imposed = ImposedValues.read(Map.of(
				"test:loot_value/high.json", "{ \"value\": 3 }",
				"test:loot_value/low.json", "{ \"value\": -0.2 }"), NO_CONDITIONS, warnings::add);

		assertEquals(Map.of("test:high", 1.0, "test:low", 0.0), imposed);
		assertEquals(2, warnings.size());
		assertTrue(warnings.stream().anyMatch(w -> w.contains("test:high")), warnings.toString());
	}

	@Test
	void anInvalidFileIsSkippedWithAWarning() {
		List<String> warnings = new ArrayList<>();

		Map<String, Double> imposed = ImposedValues.read(Map.of(
				"test:loot_value/no_value.json", "{ }",
				"test:loot_value/text.json", "{ \"value\": \"high\" }",
				"test:loot_value/broken.json", "{ \"value\": ",
				"test:loot_value/ok.json", "{ \"value\": 0.3 }"), NO_CONDITIONS, warnings::add);

		assertEquals(Map.of("test:ok", 0.3), imposed);
		assertEquals(3, warnings.size());
	}

	@Test
	void aFileWhoseLoadConditionIsFalseImposesNothingSilently() {
		List<String> warnings = new ArrayList<>();

		Map<String, Double> imposed = ImposedValues.read(Map.of(
				"test:loot_value/absent_mod.json",
				"{ \"fabric:load_conditions\": { \"condition\": \"test:false\" }, \"value\": 0.5 }"),
				TEST_CONDITIONS, warnings::add);

		assertEquals(Map.of(), imposed);
		assertTrue(warnings.isEmpty(), warnings.toString());
	}

	@Test
	void aFileWhoseLoadConditionIsTrueImposesItsValueLikeAFileWithoutCondition() {
		List<String> warnings = new ArrayList<>();

		Map<String, Double> imposed = ImposedValues.read(Map.of(
				"test:loot_value/present_mod.json",
				"{ \"fabric:load_conditions\": { \"condition\": \"test:true\" }, \"value\": 0.5 }",
				"test:loot_value/unconditional.json", "{ \"value\": 0.25 }"),
				TEST_CONDITIONS, warnings::add);

		assertEquals(Map.of("test:present_mod", 0.5, "test:unconditional", 0.25), imposed);
		assertTrue(warnings.isEmpty(), warnings.toString());
	}

	@Test
	void aMalformedLoadConditionIsReportedAsAnInvalidFileAndSkipped() {
		List<String> warnings = new ArrayList<>();

		Map<String, Double> imposed = ImposedValues.read(Map.of(
				"test:loot_value/malformed.json",
				"{ \"fabric:load_conditions\": { \"condition\": \"test:nonsense\" }, \"value\": 0.5 }"),
				TEST_CONDITIONS, warnings::add);

		assertEquals(Map.of(), imposed);
		assertEquals(1, warnings.size());
		assertTrue(warnings.getFirst().startsWith("Invalid imposed loot value file test:loot_value/malformed.json"), warnings.toString());
	}
}
