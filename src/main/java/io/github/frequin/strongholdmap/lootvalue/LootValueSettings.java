package io.github.frequin.strongholdmap.lootvalue;

import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Function;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;

import net.minecraft.resources.Identifier;

/**
 * Loot value settings, read from {@code data/stronghold_map/loot_value_settings.json}.
 * Item keys of the Scale are item ids or item tags ({@code #ns:tag}).
 */
public record LootValueSettings(
		String referenceTable,
		double maxChance,
		double exponent,
		double structureDivisor,
		Map<String, Double> items,
		double enchantWithLevelsPerLevel,
		double enchantRandomly,
		double enchantmentPerLevel) {

	public static final LootValueSettings DEFAULTS = new LootValueSettings(
			"minecraft:chests/end_city_treasure", 0.5, 2.0, 4.0, defaultItems(), 0.15, 0.5, 1);

	public LootValueSettings {
		items = Map.copyOf(items);
	}

	/**
	 * Reads a settings file. Missing fields take the default value.
	 *
	 * @throws IllegalArgumentException if the file is malformed or a value is out of bounds
	 */
	public static LootValueSettings parse(JsonElement json) {
		JsonObject root = object(json, "settings");
		JsonObject scale = root.has("scale") ? object(root.get("scale"), "scale") : new JsonObject();
		LootValueSettings d = DEFAULTS;

		String reference = root.has("reference_table") ? id(string(root.get("reference_table"), "reference_table"), "reference_table") : d.referenceTable;
		double maxChance = number(root, "max_chance", d.maxChance, 0, 1);
		double exponent = number(root, "exponent", d.exponent, 0.1, 10);
		double structureDivisor = number(root, "structure_divisor", d.structureDivisor, 1, 1000);
		Map<String, Double> items = d.items;
		if (scale.has("items")) {
			items = new LinkedHashMap<>();
			for (Map.Entry<String, JsonElement> e : object(scale.get("items"), "scale.items").entrySet()) {
				String key = e.getKey();
				id(key.startsWith("#") ? key.substring(1) : key, "scale.items key");
				items.put(key, number(e.getValue(), "scale.items." + key, 0, Double.MAX_VALUE));
			}
		}
		double perLevel = number(scale, "enchant_with_levels_per_level", d.enchantWithLevelsPerLevel, 0, Double.MAX_VALUE);
		double randomly = number(scale, "enchant_randomly", d.enchantRandomly, 0, Double.MAX_VALUE);
		double perEnchantmentLevel = number(scale, "enchantment_per_level", d.enchantmentPerLevel, 0, Double.MAX_VALUE);
		return new LootValueSettings(reference, maxChance, exponent, structureDivisor, items, perLevel, randomly, perEnchantmentLevel);
	}

	/**
	 * Reads the settings file contents, or keeps {@code previous} (reporting the error) if the file
	 * is absent or invalid.
	 */
	public static LootValueSettings readOrKeep(Optional<String> contents, LootValueSettings previous, Consumer<String> onError) {
		if (contents.isEmpty()) {
			onError.accept("loot_value_settings.json not found, keeping the previous settings");
			return previous;
		}
		try {
			return parse(JsonParser.parseString(contents.get()));
		} catch (JsonParseException | IllegalArgumentException e) {
			onError.accept("Invalid loot_value_settings.json, keeping the previous settings: " + e.getMessage());
			return previous;
		}
	}

	/**
	 * The Scale resolved to item ids. An item listed by id takes that value; otherwise the highest
	 * value among the tags that contain it.
	 *
	 * @param tagMembers item ids of a tag (given without {@code #}); empty if the tag is unknown
	 */
	public Scale scale(Function<String, Collection<String>> tagMembers) {
		Map<String, Double> byItem = new HashMap<>();
		items.forEach((key, points) -> {
			if (key.startsWith("#")) {
				for (String item : tagMembers.apply(key.substring(1))) {
					byItem.merge(item, points, Math::max);
				}
			}
		});
		items.forEach((key, points) -> {
			if (!key.startsWith("#")) {
				byItem.put(key, points);
			}
		});
		return new Scale(byItem, enchantWithLevelsPerLevel, enchantRandomly, enchantmentPerLevel);
	}

	/** Chance that a container whose table has this Loot Value receives a Waypoint. */
	public double chance(double value) {
		return maxChance * Math.pow(value, exponent);
	}

	/**
	 * Same, for a container of a structure instance where {@code waypointsInStructure} Waypoints were already placed:
	 * each one divides the chance by {@code structureDivisor}, so that structures with many containers do not hand out
	 * many Waypoints.
	 */
	public double chance(double value, int waypointsInStructure) {
		return chance(value) / Math.pow(structureDivisor, waypointsInStructure);
	}

	// ---- JSON helpers ----

	private static JsonObject object(JsonElement json, String what) {
		if (json == null || !json.isJsonObject()) {
			throw new IllegalArgumentException(what + ": expected an object");
		}
		return json.getAsJsonObject();
	}

	private static String string(JsonElement json, String what) {
		if (!(json instanceof JsonPrimitive p) || !p.isString()) {
			throw new IllegalArgumentException(what + ": expected a string");
		}
		return p.getAsString();
	}

	private static String id(String value, String what) {
		if (Identifier.tryParse(value) == null || !value.contains(":")) {
			throw new IllegalArgumentException(what + ": invalid identifier '" + value + "'");
		}
		return value;
	}

	private static double number(JsonObject object, String key, double fallback, double min, double max) {
		return object.has(key) ? number(object.get(key), key, min, max) : fallback;
	}

	private static double number(JsonElement json, String what, double min, double max) {
		if (!(json instanceof JsonPrimitive p) || !p.isNumber()) {
			throw new IllegalArgumentException(what + ": expected a number");
		}
		double value = p.getAsDouble();
		if (!(value >= min && value <= max)) {
			throw new IllegalArgumentException(what + ": " + value + " is out of bounds [" + min + ", " + max + "]");
		}
		return value;
	}

	private static Map<String, Double> defaultItems() {
		Map<String, Double> m = new LinkedHashMap<>();
		Object[] pairs = {
				"diamond", 1, "diamond_ore", 1, "deepslate_diamond_ore", 1, "diamond_block", 9,
				"diamond_sword", 2, "diamond_spear", 1, "diamond_pickaxe", 3, "diamond_axe", 3, "diamond_shovel", 1,
				"diamond_hoe", 2, "diamond_helmet", 5, "diamond_chestplate", 8, "diamond_leggings", 7, "diamond_boots", 4,
				"ancient_debris", 4, "netherite_scrap", 4, "netherite_ingot", 16, "netherite_block", 144,
				"netherite_sword", 18, "netherite_spear", 17, "netherite_pickaxe", 19, "netherite_axe", 19,
				"netherite_shovel", 17, "netherite_hoe", 18, "netherite_helmet", 21, "netherite_chestplate", 24,
				"netherite_leggings", 23, "netherite_boots", 20, "netherite_upgrade_smithing_template", 8,
				"elytra", 32, "totem_of_undying", 16, "golden_apple", 2, "enchanted_golden_apple", 24 };
		for (int i = 0; i < pairs.length; i += 2) {
			m.put("minecraft:" + pairs[i], ((Integer) pairs[i + 1]).doubleValue());
		}
		return m;
	}
}
