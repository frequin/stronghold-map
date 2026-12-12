package io.github.frequin.strongholdmap.gametest;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.npc.villager.VillagerData;
import net.minecraft.world.entity.npc.villager.VillagerProfession;
import net.minecraft.world.entity.npc.wanderingtrader.WanderingTrader;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.item.trading.VillagerTrade;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;

import io.github.frequin.strongholdmap.StrongholdMap;
import io.github.frequin.strongholdmap.item.ModItems;
import io.github.frequin.strongholdmap.trade.WaypointTrade;

/** Wandering trader offer: 1 Waypoint for 1 enchanted golden apple. */
public class WaypointTradeGameTests {

	static boolean isWaypointTrade(MerchantOffer offer) {
		return offer.getResult().is(Items.ENCHANTED_GOLDEN_APPLE)
			&& offer.getItemCostA().item().value() == ModItems.MAP_WAYPOINT;
	}

	static long countWaypointTrades(MerchantOffers offers) {
		return offers.stream().filter(WaypointTradeGameTests::isWaypointTrade).count();
	}

	@GameTest
	public void newWanderingTraderOffersWaypointTradeLastAndOnce(GameTestHelper helper) {
		WanderingTrader trader = helper.spawn(EntityTypes.WANDERING_TRADER, new BlockPos(1, 1, 1));
		MerchantOffers offers = trader.getOffers();
		helper.assertTrue(offers.size() > 1, "vanilla offers are kept: " + offers.size());
		helper.assertTrue(countWaypointTrades(offers) == 1, "waypoint trade count " + countWaypointTrades(offers));
		MerchantOffer last = offers.getLast();
		helper.assertTrue(isWaypointTrade(last), "last offer " + last.getItemCostA() + " -> " + last.getResult());
		helper.assertTrue(last.getItemCostA().count() == 1 && last.getResult().getCount() == 1, "1 waypoint -> 1 apple");
		helper.assertTrue(last.getItemCostB().isEmpty(), "no second cost");
		helper.assertTrue(last.getMaxUses() == 1, "max uses " + last.getMaxUses());
		helper.assertTrue(!last.shouldRewardExp() && last.getXp() == 0, "no experience");
		helper.succeed();
	}

	@GameTest
	public void villagersNeverOfferWaypointTrade(GameTestHelper helper) {
		var professions = helper.getLevel().registryAccess().lookupOrThrow(Registries.VILLAGER_PROFESSION);
		int generated = 0;
		for (Holder<VillagerProfession> profession : professions.listElements().toList()) {
			for (int level = VillagerData.MIN_VILLAGER_LEVEL; level <= VillagerData.MAX_VILLAGER_LEVEL; level++) {
				// A fresh villager per profession and level: its offers are generated on first access.
				Villager villager = EntityTypes.VILLAGER.create(helper.getLevel(), EntitySpawnReason.COMMAND);
				villager.setVillagerData(villager.getVillagerData().withProfession(profession).withLevel(level));
				MerchantOffers offers = villager.getOffers();
				generated += offers.size();
				helper.assertTrue(countWaypointTrades(offers) == 0, "villager " + profession.getRegisteredName() + " level " + level + " offers the waypoint trade");
			}
		}
		helper.assertTrue(generated > 0, "no villager offer was generated");
		helper.succeed();
	}

	@GameTest
	public void missingDefinitionAddsNoOfferWithoutError(GameTestHelper helper) {
		WanderingTrader trader = helper.spawn(EntityTypes.WANDERING_TRADER, new BlockPos(1, 1, 1));
		int before = trader.getOffers().size();
		ResourceKey<VillagerTrade> missing = ResourceKey.create(Registries.VILLAGER_TRADE,
			StrongholdMap.id("removed_by_datapack"));
		WaypointTrade.appendTo(trader, helper.getLevel(), missing);
		helper.assertTrue(trader.getOffers().size() == before, "an offer was added for a missing definition");
		// Control: the same path does add the offer when the definition exists.
		WaypointTrade.appendTo(trader, helper.getLevel(), WaypointTrade.DEFINITION);
		helper.assertTrue(trader.getOffers().size() == before + 1, "the present definition adds no offer");
		helper.succeed();
	}

	@GameTest
	public void definitionIsInNoTradeSet(GameTestHelper helper) {
		var registries = helper.getLevel().registryAccess();
		Holder<VillagerTrade> definition = registries.lookupOrThrow(Registries.VILLAGER_TRADE).getOrThrow(WaypointTrade.DEFINITION);
		registries.lookupOrThrow(Registries.TRADE_SET).listElements().forEach(tradeSet ->
			helper.assertTrue(!tradeSet.value().trades().contains(definition), "trade set " + tradeSet.getRegisteredName() + " cites the definition"));
		helper.succeed();
	}

	@GameTest
	public void traderSavedBeforeInstallKeepsItsOffers(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		WanderingTrader old = helper.spawn(EntityTypes.WANDERING_TRADER, new BlockPos(1, 1, 1));
		// Offers generated before the mod was installed: the vanilla offers, without the Waypoint trade.
		MerchantOffers vanillaOffers = new MerchantOffers();
		old.getOffers().stream().filter(offer -> !isWaypointTrade(offer)).forEach(vanillaOffers::add);
		helper.assertTrue(!vanillaOffers.isEmpty(), "no vanilla offer");
		TagValueOutput output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, level.registryAccess());
		old.saveWithoutId(output);
		output.store("Offers", MerchantOffers.CODEC, vanillaOffers);
		CompoundTag saved = output.buildResult();

		WanderingTrader loaded = EntityTypes.WANDERING_TRADER.create(level, EntitySpawnReason.LOAD);
		loaded.load(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), saved));
		MerchantOffers offers = loaded.getOffers();
		helper.assertTrue(offers.size() == vanillaOffers.size(), "offers " + offers.size() + " instead of " + vanillaOffers.size());
		helper.assertTrue(countWaypointTrades(offers) == 0, "a trader saved before install got the waypoint trade");
		helper.succeed();
	}
}
