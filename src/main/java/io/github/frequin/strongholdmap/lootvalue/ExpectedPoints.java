package io.github.frequin.strongholdmap.lootvalue;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;

import io.github.frequin.strongholdmap.lootvalue.LootModel.Alternatives;
import io.github.frequin.strongholdmap.lootvalue.LootModel.Condition;
import io.github.frequin.strongholdmap.lootvalue.LootModel.Empty;
import io.github.frequin.strongholdmap.lootvalue.LootModel.Entry;
import io.github.frequin.strongholdmap.lootvalue.LootModel.Group;
import io.github.frequin.strongholdmap.lootvalue.LootModel.Item;
import io.github.frequin.strongholdmap.lootvalue.LootModel.Modifier;
import io.github.frequin.strongholdmap.lootvalue.LootModel.Nested;
import io.github.frequin.strongholdmap.lootvalue.LootModel.Pool;
import io.github.frequin.strongholdmap.lootvalue.LootModel.Sequence;
import io.github.frequin.strongholdmap.lootvalue.LootModel.Table;
import io.github.frequin.strongholdmap.lootvalue.LootModel.TableRef;
import io.github.frequin.strongholdmap.lootvalue.LootModel.Tag;

/**
 * Exact expected points of the Scale for one draw of a loot table.
 *
 * <p>Rules: mean rolls per pool; each roll picks one of the expanded entries by weight; conditions
 * count at their probability (independent of each other), context conditions at 50 %; item
 * functions are applied in order entry → enclosing composite entries → pool → table, as in the
 * game; nested tables are followed, and every stack they give then goes through the functions of
 * the {@code loot_table} entry and of everything around it. A table already being computed counts 0.
 *
 * <p>Not thread-safe; one instance per computation (it memoises table points).
 */
public final class ExpectedPoints {

	/** Above this many combined expansion outcomes in a pool, inclusion is averaged instead. */
	private static final int MAX_OUTCOMES = 4096;

	private final Scale scale;
	private final Function<String, Optional<Table>> tables;
	private final Map<Memo, Double> memo = new HashMap<>();
	private final Set<String> inProgress = new HashSet<>();
	private int cycleCuts;

	public ExpectedPoints(Scale scale, Function<String, Optional<Table>> tables) {
		this.scale = scale;
		this.tables = tables;
	}

	/** Points of a table seen from its caller, through the functions applied around it. */
	private record Memo(String tableId, Modifier outer) {
	}

	/** Points of the table with this id; 0 if it does not exist. */
	public double of(String tableId) {
		return of(tableId, Modifier.NONE);
	}

	public double of(Table table) {
		return of(table, Modifier.NONE);
	}

	private double of(String tableId, Modifier outer) {
		Memo key = new Memo(tableId, outer);
		Double known = memo.get(key);
		if (known != null) {
			return known;
		}
		if (inProgress.contains(tableId)) {
			cycleCuts++;
			return 0;
		}
		Optional<Table> table = tables.apply(tableId);
		if (table.isEmpty()) {
			return 0;
		}
		int cutsBefore = cycleCuts;
		inProgress.add(tableId);
		double points;
		try {
			points = of(table.get(), outer);
		} finally {
			inProgress.remove(tableId);
		}
		// A result truncated by a cycle depends on where the walk started: do not reuse it.
		if (cycleCuts == cutsBefore) {
			memo.put(key, points);
		}
		return points;
	}

	private double of(Table table, Modifier outer) {
		Modifier tableAndOuter = chain(table.modifier(), outer);
		double total = 0;
		for (Pool pool : table.pools()) {
			total += poolPoints(pool, tableAndOuter);
		}
		return total;
	}

	// ---- pools and entries ----

	private record Leaf(double weight, double value) {
	}

	/** One way the entries of a pool can expand, with its probability. */
	private record Outcome(double probability, List<Leaf> leaves) {
	}

	private double poolPoints(Pool pool, Modifier tableAndOuter) {
		double p = probability(pool.condition());
		if (p == 0 || pool.rolls() <= 0) {
			return 0;
		}
		Modifier outer = chain(pool.modifier(), tableAndOuter);
		List<Outcome> outcomes = List.of(new Outcome(1, List.of()));
		for (Entry entry : pool.entries()) {
			outcomes = combine(outcomes, expand(entry, outer));
		}
		double perRoll = 0;
		for (Outcome outcome : outcomes) {
			perRoll += outcome.probability() * pick(outcome.leaves());
		}
		return p * pool.rolls() * perRoll;
	}

	/** Expected value of one weighted pick among the leaves (nothing if total weight is 0). */
	private static double pick(List<Leaf> leaves) {
		double weights = 0;
		double weighted = 0;
		for (Leaf leaf : leaves) {
			weights += leaf.weight();
			weighted += leaf.weight() * leaf.value();
		}
		return weights == 0 ? 0 : weighted / weights;
	}

	/** Distribution of the leaves an entry adds, its own condition included. */
	private List<Outcome> expand(Entry entry, Modifier outer) {
		double q = probability(entry.condition());
		List<Outcome> result = new ArrayList<>();
		if (q < 1) {
			result.add(new Outcome(1 - q, List.of()));
		}
		if (q > 0) {
			result.addAll(scaled(expandPassed(entry, outer), q));
		}
		return result;
	}

	/** Distribution of the leaves an entry adds once its own condition passed. */
	private List<Outcome> expandPassed(Entry entry, Modifier outer) {
		return switch (entry) {
			case Item item -> single(leaf(item.weight(), itemValue(List.of(item.item()), chain(item.modifier(), outer))));
			case Empty empty -> single(leaf(empty.weight(), 0));
			case Tag tag -> tag.expand()
					? single(tag.items().stream().map(i -> leaf(tag.weight(), itemValue(List.of(i), chain(tag.modifier(), outer)))).toList())
					: single(leaf(tag.weight(), itemValue(tag.items(), chain(tag.modifier(), outer))));
			case Nested nested -> {
				Modifier around = chain(nested.modifier(), outer);
				yield nested.expand()
						? single(nested.tables().stream().map(t -> leaf(nested.weight(), tablePoints(t, around))).toList())
						: single(leaf(nested.weight(), nested.tables().stream().mapToDouble(t -> tablePoints(t, around)).sum()));
			}
			case Group group -> {
				Modifier around = chain(group.modifier(), outer);
				List<Outcome> acc = List.of(new Outcome(1, List.of()));
				for (Entry child : group.children()) {
					acc = combine(acc, expand(child, around));
				}
				yield acc;
			}
			case Alternatives alternatives -> {
				Modifier around = chain(alternatives.modifier(), outer);
				List<Outcome> result = new ArrayList<>();
				double remaining = 1;
				for (Entry child : alternatives.children()) {
					double q = probability(child.condition());
					if (q > 0) {
						result.addAll(scaled(expandPassed(child, around), remaining * q));
					}
					remaining *= 1 - q;
				}
				if (remaining > 0) {
					result.add(new Outcome(remaining, List.of()));
				}
				yield result;
			}
			case Sequence sequence -> {
				Modifier around = chain(sequence.modifier(), outer);
				List<Outcome> result = new ArrayList<>();
				List<Outcome> passed = List.of(new Outcome(1, List.of()));
				for (Entry child : sequence.children()) {
					double q = probability(child.condition());
					if (q < 1) {
						result.addAll(scaled(passed, 1 - q));
					}
					if (q == 0) {
						passed = List.of();
						break;
					}
					passed = combine(scaled(passed, q), expandPassed(child, around));
				}
				result.addAll(passed);
				yield result;
			}
		};
	}

	private double tablePoints(TableRef ref, Modifier outer) {
		return switch (ref) {
			case TableRef.ById byId -> of(byId.id(), outer);
			case TableRef.Inline inline -> of(inline.table(), outer);
		};
	}

	private static Leaf leaf(int weight, double value) {
		return new Leaf(Math.max(weight, 0), value);
	}

	private static List<Outcome> single(Leaf leaf) {
		return List.of(new Outcome(1, List.of(leaf)));
	}

	private static List<Outcome> single(List<Leaf> leaves) {
		return List.of(new Outcome(1, leaves));
	}

	private static List<Outcome> scaled(List<Outcome> outcomes, double factor) {
		return outcomes.stream().map(o -> new Outcome(o.probability() * factor, o.leaves())).toList();
	}

	/** Independent combination: every pair of outcomes, leaves concatenated. */
	private static List<Outcome> combine(List<Outcome> left, List<Outcome> right) {
		if (left.size() * right.size() > MAX_OUTCOMES) {
			return combine(List.of(average(left)), List.of(average(right)));
		}
		List<Outcome> result = new ArrayList<>(left.size() * right.size());
		for (Outcome a : left) {
			for (Outcome b : right) {
				double p = a.probability() * b.probability();
				if (p == 0) {
					continue;
				}
				List<Leaf> leaves = new ArrayList<>(a.leaves().size() + b.leaves().size());
				leaves.addAll(a.leaves());
				leaves.addAll(b.leaves());
				result.add(new Outcome(p, leaves));
			}
		}
		return result;
	}

	/**
	 * Fallback for very large pools: one outcome whose leaf weights are scaled by their inclusion
	 * probability. Leaves of equal value are merged (a pick only depends on the sums of weights).
	 */
	private static Outcome average(List<Outcome> outcomes) {
		double total = outcomes.stream().mapToDouble(Outcome::probability).sum();
		Map<Double, Double> weightByValue = new LinkedHashMap<>();
		for (Outcome outcome : outcomes) {
			for (Leaf leaf : outcome.leaves()) {
				weightByValue.merge(leaf.value(), leaf.weight() * outcome.probability() / total, Double::sum);
			}
		}
		List<Leaf> leaves = new ArrayList<>();
		weightByValue.forEach((value, weight) -> leaves.add(new Leaf(weight, value)));
		return new Outcome(total, leaves);
	}

	// ---- items and functions ----

	/** Expected stacks of one leaf: per item, probability that the stack is that item and expected count. */
	private static final class Stacks {
		final Map<String, double[]> byItem = new LinkedHashMap<>();
		double enchantPoints;

		static Stacks of(List<String> items) {
			Stacks s = new Stacks();
			for (String item : items) {
				s.add(item, 1, 1);
			}
			return s;
		}

		void add(String item, double probability, double count) {
			double[] qc = byItem.computeIfAbsent(item, k -> new double[2]);
			qc[0] += probability;
			qc[1] += count;
		}

		double presence() {
			return byItem.values().stream().mapToDouble(qc -> qc[0]).sum();
		}

		Stacks copy() {
			Stacks s = new Stacks();
			byItem.forEach((item, qc) -> s.add(item, qc[0], qc[1]));
			s.enchantPoints = enchantPoints;
			return s;
		}

		/** {@code p·a + (1−p)·b}. */
		static Stacks mix(double p, Stacks a, Stacks b) {
			Stacks s = new Stacks();
			a.byItem.forEach((item, qc) -> s.add(item, p * qc[0], p * qc[1]));
			b.byItem.forEach((item, qc) -> s.add(item, (1 - p) * qc[0], (1 - p) * qc[1]));
			s.enchantPoints = p * a.enchantPoints + (1 - p) * b.enchantPoints;
			return s;
		}
	}

	private double itemValue(List<String> items, Modifier modifier) {
		Stacks stacks = apply(modifier, Stacks.of(items));
		double points = stacks.enchantPoints;
		for (Map.Entry<String, double[]> e : stacks.byItem.entrySet()) {
			points += e.getValue()[1] * scale.pointsOf(e.getKey());
		}
		return points;
	}

	private Stacks apply(Modifier modifier, Stacks in) {
		if (modifier instanceof Modifier.Chain chain) {
			Stacks s = in;
			for (Modifier f : chain.functions()) {
				s = apply(f, s);
			}
			return s;
		}
		double p = probability(conditionOf(modifier));
		if (p == 0) {
			return in;
		}
		Stacks applied = applyUnconditionally(modifier, in);
		return p == 1 ? applied : Stacks.mix(p, applied, in);
	}

	private Stacks applyUnconditionally(Modifier modifier, Stacks in) {
		Stacks out = in.copy();
		switch (modifier) {
			case Modifier.Chain chain -> throw new IllegalStateException("handled by apply");
			case Modifier.SetCount setCount -> out.byItem.values().forEach(qc ->
					qc[1] = setCount.add() ? qc[1] + qc[0] * setCount.mean() : qc[0] * setCount.mean());
			case Modifier.SetItem setItem -> {
				double q = 0;
				double c = 0;
				for (double[] qc : in.byItem.values()) {
					q += qc[0];
					c += qc[1];
				}
				out.byItem.clear();
				out.add(setItem.item(), q, c);
			}
			case Modifier.EnchantWithLevels e -> out.enchantPoints += scale.enchantWithLevelsPerLevel() * e.meanLevels() * in.presence();
			case Modifier.EnchantRandomly e -> out.enchantPoints += scale.enchantRandomly() * in.presence();
			case Modifier.SetEnchantments e -> out.enchantPoints += scale.enchantmentPerLevel() * e.totalLevels() * in.presence();
			case Modifier.Discard d -> {
				out.byItem.clear();
				out.enchantPoints = 0;
			}
			case Modifier.Filtered f -> {
				return Stacks.mix(probability(Condition.CONTEXTUAL), apply(f.onPass(), in), apply(f.onFail(), in));
			}
		}
		return out;
	}

	private static Condition conditionOf(Modifier modifier) {
		return switch (modifier) {
			case Modifier.Chain c -> Condition.ALWAYS;
			case Modifier.SetCount m -> m.condition();
			case Modifier.SetItem m -> m.condition();
			case Modifier.EnchantWithLevels m -> m.condition();
			case Modifier.EnchantRandomly m -> m.condition();
			case Modifier.SetEnchantments m -> m.condition();
			case Modifier.Discard m -> m.condition();
			case Modifier.Filtered m -> m.condition();
		};
	}

	private static Modifier chain(Modifier first, Modifier then) {
		List<Modifier> all = new ArrayList<>();
		for (Modifier m : List.of(first, then)) {
			if (m instanceof Modifier.Chain c) {
				all.addAll(c.functions());
			} else {
				all.add(m);
			}
		}
		return new Modifier.Chain(all);
	}

	// ---- conditions ----

	static double probability(Condition condition) {
		return switch (condition) {
			case Condition.Chance chance -> Math.clamp(chance.probability(), 0.0, 1.0);
			case Condition.Inverted inverted -> 1 - probability(inverted.term());
			case Condition.AllOf allOf -> allOf.terms().stream().mapToDouble(ExpectedPoints::probability).reduce(1, (a, b) -> a * b);
			case Condition.AnyOf anyOf -> 1 - anyOf.terms().stream().mapToDouble(t -> 1 - probability(t)).reduce(1, (a, b) -> a * b);
			case Condition.Contextual contextual -> 0.5;
		};
	}
}
