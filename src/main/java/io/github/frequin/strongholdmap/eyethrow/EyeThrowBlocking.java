package io.github.frequin.strongholdmap.eyethrow;

import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.fabricmc.fabric.api.gamerule.v1.GameRuleBuilder;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gamerules.GameRule;
import net.minecraft.world.level.gamerules.GameRuleCategory;

import io.github.frequin.strongholdmap.StrongholdMap;

/**
 * Blocks throwing ender eyes in the air while the gamerule {@code stronghold_map:block_eye_throw} is on.
 * Placing an eye in a portal frame goes through {@code useOn} and is not affected.
 */
public final class EyeThrowBlocking {

	public static final GameRule<Boolean> BLOCK_EYE_THROW = GameRuleBuilder.forBoolean(true)
			.category(GameRuleCategory.PLAYER)
			.buildAndRegister(StrongholdMap.id("block_eye_throw"));

	public static final String BLOCKED_MESSAGE = StrongholdMap.MOD_ID + ".eye_throw_blocked";

	private EyeThrowBlocking() {
	}

	public static void init() {
		UseItemCallback.EVENT.register(EyeThrowBlocking::onUseItem);
	}

	private static InteractionResult onUseItem(Player player, Level level, InteractionHand hand) {
		// Server-side only: a non-PASS result on the client would stop the packet, and the server would never say why.
		if (!(level instanceof ServerLevel serverLevel) || !player.getItemInHand(hand).is(Items.ENDER_EYE)) {
			return InteractionResult.PASS;
		}
		if (!serverLevel.getGameRules().get(BLOCK_EYE_THROW)) {
			return InteractionResult.PASS;
		}
		player.sendOverlayMessage(Component.translatable(BLOCKED_MESSAGE));
		return InteractionResult.FAIL;
	}
}
