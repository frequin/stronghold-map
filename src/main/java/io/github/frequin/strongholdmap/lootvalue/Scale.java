package io.github.frequin.strongholdmap.lootvalue;

import java.util.Map;

/**
 * Scale resolved for the calculation: points per item id (tags already expanded) and the
 * enchantment rules.
 */
public record Scale(
		Map<String, Double> itemPoints,
		double enchantWithLevelsPerLevel,
		double enchantRandomly,
		double enchantmentPerLevel) {

	public Scale {
		itemPoints = Map.copyOf(itemPoints);
	}

	public double pointsOf(String item) {
		return itemPoints.getOrDefault(item, 0.0);
	}
}
