package io.github.frequin.strongholdmap.lootvalue;

import java.util.List;

/**
 * Pure model of a loot table, reduced to what the expected-points calculation needs.
 * Built from Minecraft's loot classes by {@code LootTableReader}; numbers are already
 * means (e.g. {@code rolls} uniform 2..6 is 4) and identifiers are plain strings.
 */
public final class LootModel {

	private LootModel() {
	}

	public record Table(List<Pool> pools, Modifier modifier) {
		public static Table of(Pool... pools) {
			return new Table(List.of(pools), Modifier.NONE);
		}
	}

	/** {@code rolls} is the mean number of rolls ({@code bonus_rolls} ignored: luck 0). */
	public record Pool(double rolls, Condition condition, Modifier modifier, List<Entry> entries) {
		public static Pool of(double rolls, Entry... entries) {
			return new Pool(rolls, Condition.ALWAYS, Modifier.NONE, List.of(entries));
		}
	}

	// ---- entries ----

	public sealed interface Entry {
		Condition condition();
	}

	/** {@code minecraft:item}. */
	public record Item(String item, int weight, Condition condition, Modifier modifier) implements Entry {
		public static Item of(String item, int weight) {
			return new Item(item, weight, Condition.ALWAYS, Modifier.NONE);
		}

		public static Item of(String item, int weight, Modifier modifier) {
			return new Item(item, weight, Condition.ALWAYS, modifier);
		}
	}

	/** {@code minecraft:empty}, and any entry that yields nothing countable ({@code dynamic}, {@code slots}). */
	public record Empty(int weight, Condition condition) implements Entry {
		public static Empty of(int weight) {
			return new Empty(weight, Condition.ALWAYS);
		}
	}

	/** {@code minecraft:tag}: {@code expand} false gives every item at once, true is one choice per item. */
	public record Tag(List<String> items, boolean expand, int weight, Condition condition, Modifier modifier) implements Entry {
	}

	/**
	 * {@code minecraft:loot_table}: a set of tables, by reference or inline. Its {@code modifier}
	 * applies to every stack the tables give, after their own functions.
	 */
	public record Nested(List<TableRef> tables, boolean expand, int weight, Condition condition, Modifier modifier) implements Entry {
		public static Nested of(String tableId, int weight) {
			return new Nested(List.of(new TableRef.ById(tableId)), false, weight, Condition.ALWAYS, Modifier.NONE);
		}
	}

	/** {@code minecraft:alternatives}: the first child whose condition passes; {@code modifier} applies to it. */
	public record Alternatives(List<Entry> children, Condition condition, Modifier modifier) implements Entry {
	}

	/** {@code minecraft:group}: every child; {@code modifier} applies to each. */
	public record Group(List<Entry> children, Condition condition, Modifier modifier) implements Entry {
	}

	/** {@code minecraft:sequence}: children in order until one's condition fails; {@code modifier} applies to each. */
	public record Sequence(List<Entry> children, Condition condition, Modifier modifier) implements Entry {
	}

	public sealed interface TableRef {
		record ById(String id) implements TableRef {
		}

		record Inline(Table table) implements TableRef {
		}
	}

	// ---- conditions ----

	public sealed interface Condition {
		Condition ALWAYS = new Chance(1);
		/** A condition that depends on the context (place, weather, player...): counted as 50 %. */
		Condition CONTEXTUAL = new Contextual();

		record Chance(double probability) implements Condition {
		}

		record Inverted(Condition term) implements Condition {
		}

		record AllOf(List<Condition> terms) implements Condition {
		}

		record AnyOf(List<Condition> terms) implements Condition {
		}

		record Contextual() implements Condition {
		}
	}

	// ---- modifiers (item functions) ----

	public sealed interface Modifier {
		Modifier NONE = new Chain(List.of());

		/** Several functions applied in order ({@code minecraft:sequence} or a list). */
		record Chain(List<Modifier> functions) implements Modifier {
		}

		record SetCount(double mean, boolean add, Condition condition) implements Modifier {
		}

		record SetItem(String item, Condition condition) implements Modifier {
		}

		record EnchantWithLevels(double meanLevels, Condition condition) implements Modifier {
		}

		record EnchantRandomly(Condition condition) implements Modifier {
		}

		/** Fixed enchantments ({@code set_enchantments}, enchantment component): sum of their levels. */
		record SetEnchantments(double totalLevels, Condition condition) implements Modifier {
		}

		record Discard(Condition condition) implements Modifier {
		}

		/** {@code minecraft:filtered}: the item filter counts as a context condition. */
		record Filtered(Modifier onPass, Modifier onFail, Condition condition) implements Modifier {
		}
	}
}
