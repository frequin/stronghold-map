package io.github.frequin.strongholdmap.mixin.trade;

import java.util.Optional;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;

/** Opens the private constructor of {@link MerchantOffer}, the only way to get {@code rewardExp = false}. */
@Mixin(MerchantOffer.class)
public interface MerchantOfferInvoker {

	@Invoker("<init>")
	static MerchantOffer strongholdMap$create(ItemCost buy, Optional<ItemCost> buyB, ItemStack result, int uses, int maxUses,
		boolean rewardExp, int specialPriceDiff, int demand, float priceMultiplier, int xp) {
		throw new AssertionError();
	}

}
