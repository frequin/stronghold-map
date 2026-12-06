package io.github.frequin.strongholdmap.lootvalue;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

class ImposedValuesTest {

	@Test
	void aFileUnderLootValueImposesTheValueOfTheTableAtTheSamePath() {
		List<String> warnings = new ArrayList<>();

		Map<String, Double> imposed = ImposedValues.read(Map.of(
				"minecraft:loot_value/chests/buried_treasure.json", "{ \"value\": 0.5 }",
				"mymod:loot_value/tower/top.json", "{\"value\": 1}"), warnings::add);

		assertEquals(Map.of("minecraft:chests/buried_treasure", 0.5, "mymod:tower/top", 1.0), imposed);
		assertTrue(warnings.isEmpty(), warnings.toString());
	}

	@Test
	void aValueOutsideZeroToOneIsBroughtBackToTheNearestBoundWithAWarning() {
		List<String> warnings = new ArrayList<>();

		Map<String, Double> imposed = ImposedValues.read(Map.of(
				"test:loot_value/high.json", "{ \"value\": 3 }",
				"test:loot_value/low.json", "{ \"value\": -0.2 }"), warnings::add);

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
				"test:loot_value/ok.json", "{ \"value\": 0.3 }"), warnings::add);

		assertEquals(Map.of("test:ok", 0.3), imposed);
		assertEquals(3, warnings.size());
	}
}
