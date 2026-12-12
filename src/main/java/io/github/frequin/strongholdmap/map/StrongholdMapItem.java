package io.github.frequin.strongholdmap.map;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;

import io.github.frequin.strongholdmap.item.TooltipItem;

/** Unlocated Map: locates itself on its first use (see {@link StrongholdMapLocation}). */
public class StrongholdMapItem extends TooltipItem {

	public StrongholdMapItem(Item.Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		return StrongholdMapLocation.use(level, player, hand);
	}

}
