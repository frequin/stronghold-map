package io.github.frequin.strongholdmap.lootvalue;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.Test;

import com.google.gson.JsonParser;

class LootValueSettingsTest {

	private static LootValueSettings parse(String json) {
		return LootValueSettings.parse(JsonParser.parseString(json));
	}

	@Test
	void theShippedFileHoldsTheSpecDefaults() throws IOException {
		String shipped = Files.readString(Path.of("src/main/resources/data/stronghold_map/loot_value_settings.json"));

		LootValueSettings settings = parse(shipped);

		assertEquals(LootValueSettings.DEFAULTS, settings);
		assertEquals("minecraft:chests/end_city_treasure", settings.referenceTable());
		assertEquals(0.5, settings.maxChance());
		assertEquals(2.0, settings.exponent());
		assertEquals(4.0, settings.structureDivisor());
		assertEquals(33, settings.items().size());
		assertEquals(144.0, settings.items().get("minecraft:netherite_block"));
		assertEquals(0.15, settings.enchantWithLevelsPerLevel());
		assertEquals(0.5, settings.enchantRandomly());
		assertEquals(1.0, settings.enchantmentPerLevel());
	}

	@Test
	void readsAFullFile() {
		LootValueSettings settings = parse("""
				{ "reference_table": "test:chests/rich", "max_chance": 0.25, "exponent": 1.5, "structure_divisor": 3,
				  "scale": { "items": { "minecraft:emerald": 0.5, "#c:gems": 2 },
				             "enchant_with_levels_per_level": 0.1, "enchant_randomly": 1, "enchantment_per_level": 2 } }""");

		assertEquals(new LootValueSettings("test:chests/rich", 0.25, 1.5, 3,
				Map.of("minecraft:emerald", 0.5, "#c:gems", 2.0), 0.1, 1, 2), settings);
	}

	@Test
	void missingFieldsTakeTheDefaults() {
		LootValueSettings settings = parse("{ \"max_chance\": 0.1 }");

		assertEquals(0.1, settings.maxChance());
		assertEquals(LootValueSettings.DEFAULTS.referenceTable(), settings.referenceTable());
		assertEquals(LootValueSettings.DEFAULTS.items(), settings.items());
	}

	@Test
	void rejectsValuesOutOfBounds() {
		for (String json : List.of(
				"{ \"max_chance\": 1.5 }",
				"{ \"max_chance\": -0.1 }",
				"{ \"exponent\": 0.05 }",
				"{ \"exponent\": 11 }",
				"{ \"structure_divisor\": 0.5 }",
				"{ \"structure_divisor\": 1001 }",
				"{ \"scale\": { \"items\": { \"minecraft:diamond\": -1 } } }",
				"{ \"scale\": { \"enchant_randomly\": -1 } }",
				"{ \"scale\": { \"enchant_with_levels_per_level\": -1 } }",
				"{ \"scale\": { \"enchantment_per_level\": -1 } }")) {
			assertThrows(IllegalArgumentException.class, () -> parse(json), json);
		}
	}

	@Test
	void rejectsMalformedFiles() {
		for (String json : List.of(
				"[]",
				"{ \"max_chance\": \"high\" }",
				"{ \"reference_table\": \"Not An Id\" }",
				"{ \"scale\": { \"items\": { \"not an id\": 1 } } }",
				"{ \"scale\": { \"items\": [] } }")) {
			assertThrows(IllegalArgumentException.class, () -> parse(json), json);
		}
	}

	@Test
	void resolvesTheScaleWithTagsAndExplicitItemsWinning() {
		LootValueSettings settings = new LootValueSettings("test:ref", 0.5, 2, 4,
				Map.of("#c:gems", 3.0, "#c:shiny", 5.0, "minecraft:emerald", 1.0), 0.15, 0.5, 1);
		Map<String, List<String>> tags = Map.of(
				"c:gems", List.of("minecraft:emerald", "minecraft:diamond", "minecraft:amethyst_shard"),
				"c:shiny", List.of("minecraft:diamond"));

		Scale scale = settings.scale(tag -> tags.getOrDefault(tag, List.of()));

		assertEquals(1.0, scale.pointsOf("minecraft:emerald"));
		assertEquals(5.0, scale.pointsOf("minecraft:diamond"));
		assertEquals(3.0, scale.pointsOf("minecraft:amethyst_shard"));
		assertEquals(0.0, scale.pointsOf("minecraft:dirt"));
		assertEquals(0.15, scale.enchantWithLevelsPerLevel());
	}

	@Test
	void eachWaypointAlreadyInTheStructureDividesTheChance() {
		LootValueSettings settings = parse("{ \"max_chance\": 0.5, \"exponent\": 1, \"structure_divisor\": 4 }");

		assertEquals(0.4, settings.chance(0.8, 0), 1e-12);
		assertEquals(0.1, settings.chance(0.8, 1), 1e-12);
		assertEquals(0.025, settings.chance(0.8, 2), 1e-12);
	}

	@Test
	void aDivisorOfOneKeepsTheChance() {
		LootValueSettings settings = parse("{ \"structure_divisor\": 1 }");

		assertEquals(settings.chance(0.6), settings.chance(0.6, 5), 1e-12);
	}

	@Test
	void anInvalidFileKeepsThePreviousSettingsAndReportsTheError() {
		LootValueSettings previous = parse("{ \"max_chance\": 0.1 }");
		List<String> errors = new ArrayList<>();

		assertEquals(previous, LootValueSettings.readOrKeep(Optional.of("{ \"max_chance\": 3 }"), previous, errors::add));
		assertEquals(previous, LootValueSettings.readOrKeep(Optional.of("{ oops"), previous, errors::add));
		assertEquals(previous, LootValueSettings.readOrKeep(Optional.empty(), previous, errors::add));
		assertEquals(3, errors.size());

		assertEquals(0.2, LootValueSettings.readOrKeep(Optional.of("{ \"max_chance\": 0.2 }"), previous, errors::add).maxChance());
		assertEquals(3, errors.size());
	}
}
