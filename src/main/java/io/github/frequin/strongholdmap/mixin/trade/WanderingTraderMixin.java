package io.github.frequin.strongholdmap.mixin.trade;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.npc.wanderingtrader.WanderingTrader;

import io.github.frequin.strongholdmap.trade.WaypointTrade;

/** Adds the Waypoint trade after the wandering trader's vanilla offers. */
@Mixin(WanderingTrader.class)
public abstract class WanderingTraderMixin {

	@Inject(method = "updateTrades", at = @At("TAIL"))
	private void strongholdMap$appendWaypointTrade(ServerLevel level, CallbackInfo ci) {
		WaypointTrade.appendTo((WanderingTrader) (Object) this, level);
	}

}
