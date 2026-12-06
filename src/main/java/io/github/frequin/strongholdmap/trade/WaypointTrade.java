package io.github.frequin.strongholdmap.trade;

import java.util.Optional;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Unit;
import net.minecraft.world.entity.npc.wanderingtrader.WanderingTrader;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.VillagerTrade;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;

import io.github.frequin.strongholdmap.StrongholdMap;
import io.github.frequin.strongholdmap.mixin.trade.MerchantOfferInvoker;

/**
 * Wandering trader offer: the mod's {@code villager_trade} definition is added as the last offer
 * of every wandering trader, without experience.
 */
public final class WaypointTrade {

	/** Definition shipped by the mod, which a datapack can change or remove. */
	public static final ResourceKey<VillagerTrade> DEFINITION = ResourceKey.create(Registries.VILLAGER_TRADE,
		StrongholdMap.id("waypoint_for_enchanted_golden_apple"));

	private WaypointTrade() {
	}

	/** Ajoute l'offre {@link #DEFINITION} en fin de liste. */
	public static void appendTo(WanderingTrader trader, ServerLevel level) {
		appendTo(trader, level, DEFINITION);
	}

	/**
	 * Adds the offer built from {@code definition} at the end of the list.
	 * Missing definition (removed by datapack) or impossible offer: nothing is added.
	 */
	public static void appendTo(WanderingTrader trader, ServerLevel level, ResourceKey<VillagerTrade> definition) {
		level.registryAccess().lookupOrThrow(Registries.VILLAGER_TRADE).get(definition).ifPresent(trade -> {
			LootContext context = new LootContext.Builder(new LootParams.Builder(level)
				.withParameter(LootContextParams.ORIGIN, trader.position())
				.withParameter(LootContextParams.THIS_ENTITY, trader)
				.withParameter(LootContextParams.ADDITIONAL_COST_COMPONENT_ALLOWED, Unit.INSTANCE)
				.create(LootContextParamSets.VILLAGER_TRADE)).create(Optional.empty());
			MerchantOffer offer = trade.value().getOffer(context);
			if (offer != null) {
				trader.getOffers().add(withoutExperience(offer));
			}
		});
	}

	/** The wandering trader ignores {@code xp} and gives experience whenever {@code rewardExp} is true. */
	private static MerchantOffer withoutExperience(MerchantOffer offer) {
		return MerchantOfferInvoker.strongholdMap$create(offer.getItemCostA(), offer.getItemCostB(), offer.getResult(),
			0, offer.getMaxUses(), false, 0, 0, offer.getPriceMultiplier(), offer.getXp());
	}

}
