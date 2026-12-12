package io.github.frequin.strongholdmap.lootvalue;

import java.util.ArrayList;
import java.util.List;
import java.util.OptionalDouble;
import java.util.function.DoubleBinaryOperator;

import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.util.random.Weighted;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.minecraft.world.level.storage.loot.providers.number.AggregateProvider;
import net.minecraft.world.level.storage.loot.providers.number.ConditionalProvider;
import net.minecraft.world.level.storage.loot.providers.number.DispatcherProvider;
import net.minecraft.world.level.storage.loot.providers.number.DistributionProvider;
import net.minecraft.world.level.storage.loot.providers.number.RangeProvider;
import net.minecraft.world.level.storage.loot.providers.number.ints.Average;
import net.minecraft.world.level.storage.loot.providers.number.ints.BinomialDistributionGenerator;
import net.minecraft.world.level.storage.loot.providers.number.ints.ConstantValue;
import net.minecraft.world.level.storage.loot.providers.number.ints.Difference;
import net.minecraft.world.level.storage.loot.providers.number.ints.FromFloat;
import net.minecraft.world.level.storage.loot.providers.number.ints.Maximum;
import net.minecraft.world.level.storage.loot.providers.number.ints.Minimum;
import net.minecraft.world.level.storage.loot.providers.number.ints.Negate;
import net.minecraft.world.level.storage.loot.providers.number.ints.Product;
import net.minecraft.world.level.storage.loot.providers.number.ints.ScoreboardValue;
import net.minecraft.world.level.storage.loot.providers.number.ints.StorageValue;
import net.minecraft.world.level.storage.loot.providers.number.ints.Sum;

/**
 * Mean value of a loot number provider ({@code ContextIntProvider}, {@code ContextFloatProvider}),
 * without a game context:
 * <ul>
 * <li>random distributions give their exact mean: constant, uniform (midpoint of its bounds),
 * binomial ({@code n·p}), weighted list;</li>
 * <li>operations (sum, difference, negation, product, average, minimum, maximum, int/float
 * conversion) apply to the means of their inputs;</li>
 * <li>a conditional value or a dispatcher weighs its branches by the probability of their
 * conditions, under the same rules as any condition (context ones at 50 %);</li>
 * <li>a scoreboard or storage value gives its {@code fallback}, its value in a world without that
 * score or storage;</li>
 * <li>anything else is only known in game (environment attribute, enchantment level, other
 * operations, providers of other mods): it is <b>unknown</b>, and so is anything built on it.</li>
 * </ul>
 * An unknown value counts 0 ({@link #of}): what cannot be known before the draw earns nothing.
 * The one exception is the chance of {@code random_chance}, read as a context condition by
 * {@link LootTableReader}.
 */
final class NumberMeans {

	private NumberMeans() {
	}

	/** Mean of the provider; 0 if it is unknown. */
	static double of(Object provider) {
		return mean(provider).orElse(0);
	}

	/** Mean of the provider; empty if it is only known in game. */
	static OptionalDouble mean(Object provider) {
		return switch (provider) {
			case ConstantValue c -> OptionalDouble.of(c.value());
			case net.minecraft.world.level.storage.loot.providers.number.floats.ConstantValue c -> OptionalDouble.of(c.value());
			case BinomialDistributionGenerator b -> combine(List.of(b.n(), b.p()), (n, p) -> n * p);
			case ScoreboardValue s -> mean(s.fallback());
			case StorageValue s -> mean(s.fallback());
			case net.minecraft.world.level.storage.loot.providers.number.floats.StorageValue s -> mean(s.fallback());
			case FromFloat f -> mean(f.input());
			case net.minecraft.world.level.storage.loot.providers.number.floats.FromInt f -> mean(f.input());
			case Negate n -> negate(mean(n.input()));
			case net.minecraft.world.level.storage.loot.providers.number.floats.Negate n -> negate(mean(n.input()));
			case Difference d -> combine(List.of(d.left(), d.right()), (a, b) -> a - b);
			case net.minecraft.world.level.storage.loot.providers.number.floats.Difference d -> combine(List.of(d.left(), d.right()), (a, b) -> a - b);
			case Sum s -> combine(list(s.inputs()), Double::sum);
			case net.minecraft.world.level.storage.loot.providers.number.floats.Sum s -> combine(list(s.inputs()), Double::sum);
			case Product p -> combine(list(p.inputs()), (a, b) -> a * b);
			case net.minecraft.world.level.storage.loot.providers.number.floats.Product p -> combine(list(p.inputs()), (a, b) -> a * b);
			case Minimum m -> combine(list(m.inputs()), Math::min);
			case net.minecraft.world.level.storage.loot.providers.number.floats.Minimum m -> combine(list(m.inputs()), Math::min);
			case Maximum m -> combine(list(m.inputs()), Math::max);
			case net.minecraft.world.level.storage.loot.providers.number.floats.Maximum m -> combine(list(m.inputs()), Math::max);
			case Average a -> average(list(a.inputs()));
			case net.minecraft.world.level.storage.loot.providers.number.floats.Average a -> average(list(a.inputs()));
			case RangeProvider<?> r -> combine(List.of(r.min(), r.max()), (a, b) -> (a + b) / 2);
			case DistributionProvider<?> d -> weighted(d.distribution().unwrap());
			case ConditionalProvider<?> c -> conditional(c);
			case DispatcherProvider<?> d -> dispatched(d);
			default -> OptionalDouble.empty();
		};
	}

	private static OptionalDouble mean(Holder<?> provider) {
		return mean(provider.value());
	}

	private static List<Holder<?>> list(HolderSet<?> inputs) {
		List<Holder<?>> list = new ArrayList<>();
		inputs.forEach(list::add);
		return list;
	}

	private static OptionalDouble negate(OptionalDouble mean) {
		return mean.isPresent() ? OptionalDouble.of(-mean.getAsDouble()) : mean;
	}

	/** Folds the means of the inputs; unknown as soon as one of them is. */
	private static OptionalDouble combine(List<? extends Holder<?>> inputs, DoubleBinaryOperator operation) {
		OptionalDouble result = OptionalDouble.empty();
		for (Holder<?> input : inputs) {
			OptionalDouble mean = mean(input);
			if (mean.isEmpty()) {
				return mean;
			}
			result = OptionalDouble.of(result.isEmpty() ? mean.getAsDouble() : operation.applyAsDouble(result.getAsDouble(), mean.getAsDouble()));
		}
		return result;
	}

	private static OptionalDouble average(List<Holder<?>> inputs) {
		OptionalDouble sum = combine(inputs, Double::sum);
		return sum.isPresent() && !inputs.isEmpty() ? OptionalDouble.of(sum.getAsDouble() / inputs.size()) : OptionalDouble.empty();
	}

	private static <T extends Holder<?>> OptionalDouble weighted(List<? extends Weighted<T>> distribution) {
		double weights = 0;
		double weighted = 0;
		for (Weighted<T> w : distribution) {
			OptionalDouble mean = mean(w.value());
			if (mean.isEmpty()) {
				return mean;
			}
			weights += w.weight();
			weighted += w.weight() * mean.getAsDouble();
		}
		return weights == 0 ? OptionalDouble.empty() : OptionalDouble.of(weighted / weights);
	}

	private static OptionalDouble conditional(ConditionalProvider<?> conditional) {
		double p = probability(conditional.condition());
		OptionalDouble onTrue = mean(conditional.onTrue());
		OptionalDouble onFalse = mean(conditional.onFalse());
		if (onTrue.isEmpty() || onFalse.isEmpty()) {
			return OptionalDouble.empty();
		}
		return OptionalDouble.of(p * onTrue.getAsDouble() + (1 - p) * onFalse.getAsDouble());
	}

	/** First case whose condition passes, else the default: like {@code alternatives}. */
	private static OptionalDouble dispatched(DispatcherProvider<?> dispatcher) {
		double remaining = 1;
		double total = 0;
		for (DispatcherProvider.Case<?> c : dispatcher.cases()) {
			double p = remaining * probability(c.condition());
			OptionalDouble value = mean(c.value());
			if (value.isEmpty()) {
				return value;
			}
			total += p * value.getAsDouble();
			remaining -= p;
		}
		OptionalDouble fallback = mean(dispatcher.defaultValue());
		return fallback.isEmpty() ? fallback : OptionalDouble.of(total + remaining * fallback.getAsDouble());
	}

	private static double probability(Holder<LootItemCondition> condition) {
		return ExpectedPoints.probability(LootTableReader.condition(condition.value()));
	}
}
