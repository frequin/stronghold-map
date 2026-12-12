package io.github.frequin.strongholdmap.lootvalue;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;

import org.junit.jupiter.api.Test;

import net.minecraft.SharedConstants;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.server.Bootstrap;
import net.minecraft.util.random.Weighted;
import net.minecraft.util.random.WeightedList;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.minecraft.world.level.storage.loot.predicates.LootItemRandomChanceCondition;
import net.minecraft.world.level.storage.loot.providers.number.floats.ContextFloatProvider;
import net.minecraft.world.level.storage.loot.providers.number.floats.FromInt;
import net.minecraft.world.level.storage.loot.providers.number.ints.BinomialDistributionGenerator;
import net.minecraft.world.level.storage.loot.providers.number.ints.ConditionalValue;
import net.minecraft.world.level.storage.loot.providers.number.ints.ConstantValue;
import net.minecraft.world.level.storage.loot.providers.number.ints.ContextIntProvider;
import net.minecraft.world.level.storage.loot.providers.number.ints.EnvironmentAttributeValue;
import net.minecraft.world.level.storage.loot.providers.number.ints.Negate;
import net.minecraft.world.level.storage.loot.providers.number.ints.ScoreboardValue;
import net.minecraft.world.level.storage.loot.providers.number.ints.Sum;
import net.minecraft.world.level.storage.loot.providers.number.ints.UniformGenerator;
import net.minecraft.world.level.storage.loot.providers.number.ints.WeightedListValue;

/** Mean value of loot number providers, without a game context. */
class NumberMeansTest {

	static {
		// The provider classes register their codecs on load.
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
	}

	private static final double EPS = 1e-6;

	/** A value the game only knows in context (an environment attribute). */
	private static final Holder<ContextIntProvider> UNKNOWN = Holder.direct(new EnvironmentAttributeValue(null));
	private static final Holder<ContextFloatProvider> UNKNOWN_CHANCE = Holder.direct(new FromInt(UNKNOWN));

	private static Holder<ContextIntProvider> constant(int value) {
		return Holder.direct(new ConstantValue(value));
	}

	private static Holder<ContextFloatProvider> constant(float value) {
		return Holder.direct(new net.minecraft.world.level.storage.loot.providers.number.floats.ConstantValue(value));
	}

	private static Holder<LootItemCondition> chance(Holder<ContextFloatProvider> probability) {
		return Holder.direct(new LootItemRandomChanceCondition(probability));
	}

	@Test
	void randomDistributionsGiveTheirMean() {
		assertEquals(3, NumberMeans.of(new ConstantValue(3)), EPS);
		assertEquals(4, NumberMeans.of(new UniformGenerator(constant(2), constant(6))), EPS);
		assertEquals(3, NumberMeans.of(new BinomialDistributionGenerator(constant(10), constant(0.3f))), EPS);
		// 1 with weight 1, 4 with weight 3
		WeightedList<Holder<ContextIntProvider>> list = WeightedList.of(List.of(new Weighted<>(constant(1), 1), new Weighted<>(constant(4), 3)));
		assertEquals(3.25, NumberMeans.of(new WeightedListValue(list)), EPS);
		assertEquals(0.25, NumberMeans.of(new net.minecraft.world.level.storage.loot.providers.number.floats.UniformGenerator(
				constant(0f), constant(0.5f))), EPS);
	}

	@Test
	void operationsApplyToTheMeansOfTheirInputs() {
		Holder<ContextIntProvider> twoToSix = Holder.direct(new UniformGenerator(constant(2), constant(6)));

		assertEquals(5, NumberMeans.of(new Sum(HolderSet.direct(List.of(twoToSix, constant(1))))), EPS);
		assertEquals(-4, NumberMeans.of(new Negate(twoToSix)), EPS);
	}

	@Test
	void aConditionalValueIsWeighedByItsConditionLikeAnyCondition() {
		// random_chance 0.25: 0.25 * 8 + 0.75 * 0
		assertEquals(2, NumberMeans.of(new ConditionalValue(chance(constant(0.25f)), constant(8), constant(0))), EPS);
		// a chance only known in game makes it a context condition: 50 %
		assertEquals(4, NumberMeans.of(new ConditionalValue(chance(UNKNOWN_CHANCE), constant(8), constant(0))), EPS);
	}

	@Test
	void aScoreboardValueGivesItsFallbackAsInAWorldWithoutThatScore() {
		assertEquals(2, NumberMeans.of(new ScoreboardValue(null, "points", constant(2))), EPS);
	}

	@Test
	void aValueOnlyKnownInGameCountsZeroAndSoDoesAnythingBuiltOnIt() {
		assertEquals(0, NumberMeans.of(UNKNOWN.value()), EPS);
		assertEquals(0, NumberMeans.of(new Sum(HolderSet.direct(List.of(UNKNOWN, constant(3))))), EPS);
	}

	@Test
	void aRandomChanceWhoseChanceIsOnlyKnownInGameIsAContextCondition() {
		assertEquals(LootModel.Condition.CONTEXTUAL, LootTableReader.condition(chance(UNKNOWN_CHANCE).value()));
		assertEquals(new LootModel.Condition.Chance(0.25), LootTableReader.condition(chance(constant(0.25f)).value()));
	}
}
