package io.github.frequin.strongholdmap.lootvalue;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.Test;

import io.github.frequin.strongholdmap.lootvalue.LootModel.Alternatives;
import io.github.frequin.strongholdmap.lootvalue.LootModel.Condition;
import io.github.frequin.strongholdmap.lootvalue.LootModel.Group;
import io.github.frequin.strongholdmap.lootvalue.LootModel.Nested;
import io.github.frequin.strongholdmap.lootvalue.LootModel.Sequence;
import io.github.frequin.strongholdmap.lootvalue.LootModel.TableRef;
import io.github.frequin.strongholdmap.lootvalue.LootModel.Tag;
import io.github.frequin.strongholdmap.lootvalue.LootModel.Empty;
import io.github.frequin.strongholdmap.lootvalue.LootModel.Item;
import io.github.frequin.strongholdmap.lootvalue.LootModel.Modifier;
import io.github.frequin.strongholdmap.lootvalue.LootModel.Pool;
import io.github.frequin.strongholdmap.lootvalue.LootModel.Table;

class ExpectedPointsTest {

	private static final double EPS = 1e-9;
	private static final String DIAMOND = "minecraft:diamond";
	private static final String EMERALD = "minecraft:emerald";
	private static final String DIRT = "minecraft:dirt";

	private static final Scale SCALE = new Scale(Map.of(DIAMOND, 1.0, EMERALD, 2.0), 0.15, 0.5, 1);

	private final Map<String, Table> registry = new HashMap<>();
	private final ExpectedPoints points = new ExpectedPoints(SCALE, id -> Optional.ofNullable(registry.get(id)));

	@Test
	void countsMeanRollsTimesMeanCountTimesItemPoints() {
		Table table = Table.of(Pool.of(2, Item.of(DIAMOND, 1, new Modifier.SetCount(3, false, Condition.ALWAYS))));

		assertEquals(6, points.of(table), EPS);
	}

	@Test
	void entriesArePickedByWeight() {
		// 1/4 diamond (1 pt), 3/4 emerald (2 pts) -> 1.75 per roll
		Table table = Table.of(Pool.of(1, Item.of(DIAMOND, 1), Item.of(EMERALD, 3)));

		assertEquals(1.75, points.of(table), EPS);
	}

	@Test
	void emptyEntriesAndItemsOutsideTheScaleCountZero() {
		Table table = Table.of(Pool.of(1, Item.of(DIAMOND, 1), Empty.of(2), Item.of(DIRT, 1)));

		assertEquals(0.25, points.of(table), EPS);
	}

	@Test
	void poolsAddUp() {
		Table table = Table.of(Pool.of(1, Item.of(DIAMOND, 1)), Pool.of(3, Item.of(EMERALD, 1)));

		assertEquals(7, points.of(table), EPS);
	}

	@Test
	void setCountWithAddAddsToTheCurrentCount() {
		Modifier twoThenPlusThree = new Modifier.Chain(List.of(
				new Modifier.SetCount(2, false, Condition.ALWAYS),
				new Modifier.SetCount(3, true, Condition.ALWAYS)));

		assertEquals(5, points.of(Table.of(Pool.of(1, Item.of(DIAMOND, 1, twoThenPlusThree)))), EPS);
	}

	@Test
	void setItemReplacesTheItemAndKeepsTheCount() {
		Modifier fourEmeralds = new Modifier.Chain(List.of(
				new Modifier.SetCount(4, false, Condition.ALWAYS),
				new Modifier.SetItem(EMERALD, Condition.ALWAYS)));

		assertEquals(8, points.of(Table.of(Pool.of(1, Item.of(DIRT, 1, fourEmeralds)))), EPS);
	}

	@Test
	void enchantmentsAddPointsFromTheScaleRules() {
		// enchant_with_levels mean 29.5 * 0.15 = 4.425 ; enchant_randomly 0.5 ; fixed levels 3 * 1
		Table withLevels = Table.of(Pool.of(1, Item.of(DIAMOND, 1, new Modifier.EnchantWithLevels(29.5, Condition.ALWAYS))));
		Table randomly = Table.of(Pool.of(1, Item.of(DIRT, 1, new Modifier.EnchantRandomly(Condition.ALWAYS))));
		Table fixed = Table.of(Pool.of(1, Item.of(DIRT, 1, new Modifier.SetEnchantments(3, Condition.ALWAYS))));

		assertEquals(5.425, points.of(withLevels), EPS);
		assertEquals(0.5, points.of(randomly), EPS);
		assertEquals(3, points.of(fixed), EPS);
	}

	@Test
	void conditionalFunctionAppliesAtItsProbability() {
		Modifier maybeFive = new Modifier.SetCount(5, false, new Condition.Chance(0.25));

		// 0.25 * 5 + 0.75 * 1
		assertEquals(2, points.of(Table.of(Pool.of(1, Item.of(DIAMOND, 1, maybeFive)))), EPS);
	}

	@Test
	void discardMakesTheItemWorthNothing() {
		Modifier discardHalf = new Modifier.Discard(new Condition.Chance(0.5));

		assertEquals(0.5, points.of(Table.of(Pool.of(1, Item.of(DIAMOND, 1, discardHalf)))), EPS);
	}

	@Test
	void poolAndTableFunctionsApplyAfterTheEntryOnes() {
		Pool pool = new Pool(1, Condition.ALWAYS, new Modifier.SetCount(2, false, Condition.ALWAYS),
				List.of(Item.of(DIAMOND, 1, new Modifier.SetCount(7, false, Condition.ALWAYS))));
		Table table = new Table(List.of(pool), new Modifier.SetItem(EMERALD, Condition.ALWAYS));

		// entry count 7, then pool count 2, then table turns it into emeralds: 2 * 2
		assertEquals(4, points.of(table), EPS);
	}

	@Test
	void conditionsCountAtTheirProbability() {
		Pool chance = new Pool(1, new Condition.Chance(0.2), Modifier.NONE, List.of(Item.of(DIAMOND, 1)));
		Pool inverted = new Pool(1, new Condition.Inverted(new Condition.Chance(0.2)), Modifier.NONE, List.of(Item.of(DIAMOND, 1)));
		Pool contextual = new Pool(1, Condition.CONTEXTUAL, Modifier.NONE, List.of(Item.of(DIAMOND, 1)));
		Pool allOf = new Pool(1, new Condition.AllOf(List.of(new Condition.Chance(0.5), Condition.CONTEXTUAL)), Modifier.NONE, List.of(Item.of(DIAMOND, 1)));
		Pool anyOf = new Pool(1, new Condition.AnyOf(List.of(new Condition.Chance(0.5), Condition.CONTEXTUAL)), Modifier.NONE, List.of(Item.of(DIAMOND, 1)));

		assertEquals(0.2, points.of(Table.of(chance)), EPS);
		assertEquals(0.8, points.of(Table.of(inverted)), EPS);
		assertEquals(0.5, points.of(Table.of(contextual)), EPS);
		assertEquals(0.25, points.of(Table.of(allOf)), EPS);
		assertEquals(0.75, points.of(Table.of(anyOf)), EPS);
	}

	@Test
	void anEntryWhoseConditionFailsIsLeftOutOfThePick() {
		// Half the time only the diamond is there (1 pt); otherwise diamond or emerald, 50/50 (1.5 pts).
		Item maybeEmerald = new Item(EMERALD, 1, new Condition.Chance(0.5), Modifier.NONE);
		Table table = Table.of(Pool.of(1, Item.of(DIAMOND, 1), maybeEmerald));

		assertEquals(1.25, points.of(table), EPS);
	}

	@Test
	void alternativesTakeTheFirstChildWhoseConditionPasses() {
		Item emerald = new Item(EMERALD, 1, Condition.CONTEXTUAL, Modifier.NONE);
		Alternatives alternatives = new Alternatives(List.of(emerald, Item.of(DIAMOND, 1)), Condition.ALWAYS, Modifier.NONE);

		// 0.5 emerald (2) + 0.5 diamond (1); never both
		assertEquals(1.5, points.of(Table.of(Pool.of(1, alternatives))), EPS);
	}

	@Test
	void groupAddsEveryChildToThePick() {
		Group group = new Group(List.of(Item.of(DIAMOND, 1), Item.of(EMERALD, 1)), Condition.ALWAYS, Modifier.NONE);

		assertEquals(1.5, points.of(Table.of(Pool.of(1, group))), EPS);
	}

	@Test
	void sequenceStopsAtTheFirstChildWhoseConditionFails() {
		Item emerald = new Item(EMERALD, 1, new Condition.Chance(0), Modifier.NONE);
		Sequence sequence = new Sequence(List.of(Item.of(DIAMOND, 1), emerald, Item.of(EMERALD, 3)), Condition.ALWAYS, Modifier.NONE);

		// only the diamond is ever expanded
		assertEquals(1, points.of(Table.of(Pool.of(1, sequence))), EPS);
	}

	@Test
	void tagEntriesGiveEveryItemOrOneOfThem() {
		Tag all = new Tag(List.of(DIAMOND, EMERALD), false, 1, Condition.ALWAYS, Modifier.NONE);
		Tag one = new Tag(List.of(DIAMOND, EMERALD), true, 1, Condition.ALWAYS, Modifier.NONE);

		assertEquals(3, points.of(Table.of(Pool.of(1, all))), EPS);
		assertEquals(1.5, points.of(Table.of(Pool.of(1, one))), EPS);
	}

	@Test
	void nestedTablesAreFollowedByIdOrInline() {
		registry.put("test:inner", Table.of(Pool.of(2, Item.of(EMERALD, 1))));
		Table inline = Table.of(Pool.of(1, Item.of(DIAMOND, 1)));
		Nested both = new Nested(List.of(new TableRef.ById("test:inner"), new TableRef.Inline(inline)), false, 1, Condition.ALWAYS, Modifier.NONE);

		assertEquals(4, points.of(Table.of(Pool.of(1, Nested.of("test:inner", 1)))), EPS);
		assertEquals(5, points.of(Table.of(Pool.of(1, both))), EPS);
		assertEquals(0, points.of(Table.of(Pool.of(1, Nested.of("test:missing", 1)))), EPS);
	}

	@Test
	void poolAndTableFunctionsApplyToTheItemsOfANestedTable() {
		registry.put("test:inner", Table.of(Pool.of(1, Item.of(DIAMOND, 1))));
		Pool pool = new Pool(1, Condition.ALWAYS, new Modifier.SetCount(3, false, Condition.ALWAYS),
				List.of(Nested.of("test:inner", 1)));
		Table outer = new Table(List.of(pool), new Modifier.SetItem(EMERALD, Condition.ALWAYS));

		// the inner diamond becomes 3, then emeralds: 3 * 2
		assertEquals(6, points.of(outer), EPS);
		// the inner table on its own is untouched
		assertEquals(1, points.of("test:inner"), EPS);
	}

	@Test
	void functionsOfALootTableEntryApplyAfterTheNestedTableOnes() {
		Table inner = new Table(List.of(Pool.of(1, Item.of(DIAMOND, 1, new Modifier.SetCount(2, false, Condition.ALWAYS)))),
				Modifier.NONE);
		registry.put("test:inner", inner);
		Nested plusOne = new Nested(List.of(new TableRef.ById("test:inner")), false, 1, Condition.ALWAYS,
				new Modifier.SetCount(1, true, Condition.ALWAYS));

		// inner count 2, then +1 from the loot_table entry
		assertEquals(3, points.of(Table.of(Pool.of(1, plusOne))), EPS);
	}

	@Test
	void functionsOfACompositeEntryApplyToEveryChild() {
		Modifier twice = new Modifier.SetCount(2, false, Condition.ALWAYS);
		Group group = new Group(List.of(Item.of(DIAMOND, 1), Item.of(EMERALD, 1)), Condition.ALWAYS, twice);
		Alternatives alternatives = new Alternatives(List.of(Item.of(DIAMOND, 1)), Condition.ALWAYS, twice);
		Sequence sequence = new Sequence(List.of(Item.of(EMERALD, 1)), Condition.ALWAYS, twice);

		// group: 2 diamonds (2) or 2 emeralds (4), 50/50
		assertEquals(3, points.of(Table.of(Pool.of(1, group))), EPS);
		assertEquals(2, points.of(Table.of(Pool.of(1, alternatives))), EPS);
		assertEquals(4, points.of(Table.of(Pool.of(1, sequence))), EPS);
	}

	@Test
	void aTableAlreadyBeingComputedCountsZero() {
		registry.put("test:a", Table.of(Pool.of(1, Item.of(DIAMOND, 1)), Pool.of(1, Nested.of("test:b", 1))));
		registry.put("test:b", Table.of(Pool.of(1, Item.of(EMERALD, 1)), Pool.of(1, Nested.of("test:a", 1))));

		// a = 1 + b, where b = 2 + (a in progress = 0)
		assertEquals(3, points.of("test:a"), EPS);
		// and the other way round, regardless of what was computed before
		assertEquals(3, points.of("test:b"), EPS);
		registry.put("test:self", Table.of(Pool.of(1, Item.of(DIAMOND, 1)), Pool.of(1, Nested.of("test:self", 1))));
		assertEquals(1, points.of("test:self"), EPS);
	}

	@Test
	void endCityTreasureIsAboutFourteenPoints() {
		// Worked example with the default Scale on minecraft:chests/end_city_treasure (26.3):
		// pool 1, rolls 2..6 (4), total weight 89:
		//   diamond w5 x 4.5 = 22.5 ; diamond gear w3 each, points 2+1+4+8+7+5+3+1 = 31 -> 93
		//   15 gear entries w3 enchanted 20..39 levels -> 45 * 29.5 * 0.15 = 199.125
		//   per roll (22.5 + 93 + 199.125) / 89 = 3.53511 ; x4 = 14.1404 (about 14.1)
		// pool 2: smithing template (0 points)
		Scale defaults = new Scale(Map.ofEntries(
				Map.entry(DIAMOND, 1.0), Map.entry("minecraft:diamond_sword", 2.0), Map.entry("minecraft:diamond_spear", 1.0),
				Map.entry("minecraft:diamond_boots", 4.0), Map.entry("minecraft:diamond_chestplate", 8.0),
				Map.entry("minecraft:diamond_leggings", 7.0), Map.entry("minecraft:diamond_helmet", 5.0),
				Map.entry("minecraft:diamond_pickaxe", 3.0), Map.entry("minecraft:diamond_shovel", 1.0)), 0.15, 0.5, 1);
		Modifier enchanted = new Modifier.EnchantWithLevels(29.5, Condition.ALWAYS);
		List<LootModel.Entry> entries = new java.util.ArrayList<>(List.of(
				Item.of(DIAMOND, 5, new Modifier.SetCount(4.5, false, Condition.ALWAYS)),
				Item.of("minecraft:iron_ingot", 10, new Modifier.SetCount(6, false, Condition.ALWAYS)),
				Item.of("minecraft:gold_ingot", 15, new Modifier.SetCount(4.5, false, Condition.ALWAYS)),
				Item.of(EMERALD, 2, new Modifier.SetCount(4, false, Condition.ALWAYS)),
				Item.of("minecraft:beetroot_seeds", 5, new Modifier.SetCount(5.5, false, Condition.ALWAYS)),
				Item.of("minecraft:saddle", 3),
				Item.of("minecraft:copper_horse_armor", 1), Item.of("minecraft:iron_horse_armor", 1),
				Item.of("minecraft:golden_horse_armor", 1), Item.of("minecraft:diamond_horse_armor", 1)));
		for (String gear : List.of("diamond_sword", "diamond_spear", "diamond_boots", "diamond_chestplate", "diamond_leggings",
				"diamond_helmet", "diamond_pickaxe", "diamond_shovel", "iron_sword", "iron_boots", "iron_chestplate",
				"iron_leggings", "iron_helmet", "iron_pickaxe", "iron_shovel")) {
			entries.add(Item.of("minecraft:" + gear, 3, enchanted));
		}
		Table endCity = new Table(List.of(
				new Pool(4, Condition.ALWAYS, Modifier.NONE, entries),
				Pool.of(1, Empty.of(14), Item.of("minecraft:spire_armor_trim_smithing_template", 1))), Modifier.NONE);

		assertEquals(14.1404, new ExpectedPoints(defaults, id -> Optional.empty()).of(endCity), 1e-4);
	}

	@Test
	void largePoolsWithManyConditionalEntriesStayTractable() {
		LootModel.Entry[] entries = new LootModel.Entry[30];
		for (int i = 0; i < entries.length; i++) {
			entries[i] = new Item(DIAMOND, 1, new Condition.Chance(0.5), Modifier.NONE);
		}

		// exact value is 1 - 0.5^30; the averaged fallback gives 1
		assertEquals(1, points.of(Table.of(Pool.of(1, entries))), 1e-6);
	}
}
