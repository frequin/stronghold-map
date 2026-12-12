package io.github.frequin.strongholdmap.lootvalue;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.entries.AlternativesEntry;
import net.minecraft.world.level.storage.loot.entries.CompositeEntryBase;
import net.minecraft.world.level.storage.loot.entries.EntryGroup;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.entries.LootPoolEntryContainer;
import net.minecraft.world.level.storage.loot.entries.NestedLootTable;
import net.minecraft.world.level.storage.loot.entries.SequentialEntry;
import net.minecraft.world.level.storage.loot.entries.TagEntry;
import net.minecraft.world.level.storage.loot.entries.UniformContainerBase;
import net.minecraft.world.level.storage.loot.functions.DiscardItem;
import net.minecraft.world.level.storage.loot.functions.EnchantRandomlyFunction;
import net.minecraft.world.level.storage.loot.functions.EnchantWithLevelsFunction;
import net.minecraft.world.level.storage.loot.functions.FilteredFunction;
import net.minecraft.world.level.storage.loot.functions.LootItemConditionalFunction;
import net.minecraft.world.level.storage.loot.functions.LootItemFunction;
import net.minecraft.world.level.storage.loot.functions.SequenceFunction;
import net.minecraft.world.level.storage.loot.functions.SetComponentsFunction;
import net.minecraft.world.level.storage.loot.functions.SetEnchantmentsFunction;
import net.minecraft.world.level.storage.loot.functions.SetItemCountFunction;
import net.minecraft.world.level.storage.loot.functions.SetItemFunction;
import net.minecraft.world.level.storage.loot.predicates.AllOfCondition;
import net.minecraft.world.level.storage.loot.predicates.AnyOfCondition;
import net.minecraft.world.level.storage.loot.predicates.InvertedLootItemCondition;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.minecraft.world.level.storage.loot.predicates.LootItemRandomChanceCondition;
import net.minecraft.world.level.storage.loot.predicates.LootItemRandomChanceWithEnchantedBonusCondition;

import io.github.frequin.strongholdmap.lootvalue.LootModel.Condition;
import io.github.frequin.strongholdmap.lootvalue.LootModel.Modifier;

/**
 * Reads Minecraft loot tables into the pure {@link LootModel}. Must run once tags are bound
 * (after the data load), since item tags and tag-based nested tables are iterated. Numbers become
 * their mean under the rules of {@link NumberMeans}; a {@code random_chance} whose chance is only
 * known in game is a context condition.
 */
public final class LootTableReader {

	private LootTableReader() {
	}

	public static LootModel.Table read(LootTable table) {
		List<LootModel.Pool> pools = new ArrayList<>();
		for (LootPool pool : table.pools) {
			pools.add(new LootModel.Pool(
					NumberMeans.of(pool.rolls.value()),
					condition(pool.condition),
					modifier(pool.modifier),
					pool.entries.stream().map(LootTableReader::entry).toList()));
		}
		return new LootModel.Table(pools, modifier(table.modifier));
	}

	// ---- entries ----

	private static LootModel.Entry entry(LootPoolEntryContainer container) {
		Condition condition = condition(container.condition);
		Modifier modifier = modifier(container.modifier);
		return switch (container) {
			case LootItem item -> new LootModel.Item(itemId(item.item), weight(item), condition, modifier);
			case TagEntry tag -> new LootModel.Tag(items(tag.tag), tag.expand, weight(tag), condition, modifier);
			case NestedLootTable nested -> new LootModel.Nested(tables(nested.value), nested.expand, weight(nested), condition, modifier);
			case AlternativesEntry alternatives -> new LootModel.Alternatives(children(alternatives), condition, modifier);
			case EntryGroup group -> new LootModel.Group(children(group), condition, modifier);
			case SequentialEntry sequence -> new LootModel.Sequence(children(sequence), condition, modifier);
			// empty, dynamic, slots, and entries of other mods: nothing countable
			case UniformContainerBase other -> new LootModel.Empty(weight(other), condition);
			default -> new LootModel.Empty(0, condition);
		};
	}

	private static int weight(UniformContainerBase container) {
		return container.weight;
	}

	private static List<LootModel.Entry> children(CompositeEntryBase composite) {
		return composite.children.stream().map(LootTableReader::entry).toList();
	}

	private static String itemId(Holder<Item> item) {
		return BuiltInRegistries.ITEM.getKey(item.value()).toString();
	}

	private static List<String> items(HolderSet<Item> items) {
		try {
			return items.stream().map(LootTableReader::itemId).toList();
		} catch (IllegalStateException unboundTag) {
			return List.of();
		}
	}

	private static List<LootModel.TableRef> tables(HolderSet<LootTable> tables) {
		List<LootModel.TableRef> refs = new ArrayList<>();
		try {
			for (Holder<LootTable> table : tables) {
				refs.add(table.unwrapKey()
						.<LootModel.TableRef>map(key -> new LootModel.TableRef.ById(key.identifier().toString()))
						.orElseGet(() -> new LootModel.TableRef.Inline(read(table.value()))));
			}
		} catch (IllegalStateException unboundTag) {
			return List.of();
		}
		return refs;
	}

	// ---- functions ----

	private static Modifier modifier(Optional<Holder<LootItemFunction>> function) {
		return function.map(f -> modifier(f.value())).orElse(Modifier.NONE);
	}

	private static Modifier modifier(LootItemFunction function) {
		if (function instanceof SequenceFunction sequence) {
			return new Modifier.Chain(sequence.functions.stream().map(f -> modifier(f.value())).toList());
		}
		if (!(function instanceof LootItemConditionalFunction conditional)) {
			return Modifier.NONE;
		}
		Condition when = condition(conditional.condition);
		return switch (conditional) {
			case SetItemCountFunction f -> new Modifier.SetCount(NumberMeans.of(f.count.value()), f.add, when);
			case SetItemFunction f -> new Modifier.SetItem(itemId(f.item), when);
			case EnchantWithLevelsFunction f -> new Modifier.EnchantWithLevels(NumberMeans.of(f.levels.value()), when);
			case EnchantRandomlyFunction f -> new Modifier.EnchantRandomly(when);
			case SetEnchantmentsFunction f -> new Modifier.SetEnchantments(
					f.enchantments.values().stream().mapToDouble(levels -> NumberMeans.of(levels.value())).sum(), when);
			case SetComponentsFunction f -> {
				double levels = levels(f.components.get(DataComponentMap.EMPTY, DataComponents.ENCHANTMENTS))
						+ levels(f.components.get(DataComponentMap.EMPTY, DataComponents.STORED_ENCHANTMENTS));
				yield levels > 0 ? new Modifier.SetEnchantments(levels, when) : Modifier.NONE;
			}
			case DiscardItem f -> new Modifier.Discard(when);
			case FilteredFunction f -> new Modifier.Filtered(modifier(f.onPass), modifier(f.onFail), when);
			default -> Modifier.NONE;
		};
	}

	private static double levels(ItemEnchantments enchantments) {
		if (enchantments == null) {
			return 0;
		}
		return enchantments.entrySet().stream().mapToInt(e -> e.getIntValue()).sum();
	}

	// ---- conditions ----

	private static Condition condition(Optional<Holder<LootItemCondition>> condition) {
		return condition.map(c -> condition(c.value())).orElse(Condition.ALWAYS);
	}

	static Condition condition(LootItemCondition condition) {
		return switch (condition) {
			case LootItemRandomChanceCondition c -> NumberMeans.mean(c.chance().value()).stream()
					.<Condition>mapToObj(Condition.Chance::new).findFirst().orElse(Condition.CONTEXTUAL);
			case LootItemRandomChanceWithEnchantedBonusCondition c -> new Condition.Chance(c.unenchantedChance());
			case InvertedLootItemCondition c -> new Condition.Inverted(condition(c.term().value()));
			case AllOfCondition c -> new Condition.AllOf(c.terms.stream().map(t -> condition(t.value())).toList());
			case AnyOfCondition c -> new Condition.AnyOf(c.terms.stream().map(t -> condition(t.value())).toList());
			default -> Condition.CONTEXTUAL;
		};
	}
}
