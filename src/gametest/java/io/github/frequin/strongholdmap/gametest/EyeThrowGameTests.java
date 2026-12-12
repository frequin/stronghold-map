package io.github.frequin.strongholdmap.gametest;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import com.mojang.authlib.GameProfile;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EndPortalFrameBlock;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** Throwing an ender eye in the air is blocked by the gamerule; placing one in a portal frame is not. */
public class EyeThrowGameTests {

	private static final String BLOCKED_MESSAGE = "stronghold_map.eye_throw_blocked";

	@GameTest
	public void throwingAnEyeInSurvivalDoesNothingAndSaysWhy(GameTestHelper helper) {
		assertThrowIsBlocked(helper, GameType.SURVIVAL);
	}

	@GameTest
	public void throwingAnEyeInCreativeDoesNothingAndSaysWhy(GameTestHelper helper) {
		assertThrowIsBlocked(helper, GameType.CREATIVE);
	}

	@GameTest(environment = "stronghold_map-gametest:eye_throw_allowed")
	public void withTheGameruleOffTheEyeBehavesAsVanillaWithoutMessage(GameTestHelper helper) {
		TestPlayer player = TestPlayer.holdingEyes(helper, GameType.SURVIVAL, 3);

		InteractionResult result = player.gameMode.useItem(player, helper.getLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND);

		// The gametest world has no stronghold: vanilla answers CONSUME without launching an eye.
		helper.assertTrue(result instanceof InteractionResult.Success success && success.swingSource() == InteractionResult.SwingSource.NONE,
				"expected vanilla CONSUME, got " + result);
		helper.assertTrue(player.overlayMessages.isEmpty(), "unexpected message " + player.overlayMessages);
		helper.succeed();
	}

	@GameTest
	public void anEyeStillGoesIntoAPortalFrame(GameTestHelper helper) {
		BlockPos frame = new BlockPos(1, 1, 1);
		helper.setBlock(frame, Blocks.END_PORTAL_FRAME);
		TestPlayer player = TestPlayer.holdingEyes(helper, GameType.SURVIVAL, 3);
		BlockPos absoluteFrame = helper.absolutePos(frame);
		BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(absoluteFrame), Direction.UP, absoluteFrame, false);

		InteractionResult result = player.gameMode.useItemOn(player, helper.getLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND, hit);

		helper.assertTrue(result.consumesAction(), "frame use should succeed, got " + result);
		helper.assertTrue(helper.getBlockState(frame).getValue(EndPortalFrameBlock.HAS_EYE), "the frame has no eye");
		helper.assertTrue(player.getMainHandItem().getCount() == 2, "one eye should be used, left " + player.getMainHandItem().getCount());
		helper.assertTrue(player.overlayMessages.isEmpty(), "unexpected message " + player.overlayMessages);
		helper.succeed();
	}

	private static void assertThrowIsBlocked(GameTestHelper helper, GameType gameType) {
		TestPlayer player = TestPlayer.holdingEyes(helper, gameType, 3);

		InteractionResult result = player.gameMode.useItem(player, helper.getLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND);

		helper.assertTrue(result instanceof InteractionResult.Fail, "expected FAIL, got " + result);
		helper.assertTrue(player.getMainHandItem().is(Items.ENDER_EYE) && player.getMainHandItem().getCount() == 3, "the eyes should stay in hand");
		helper.assertTrue(!player.isUsingItem(), "the player should not be using the eye");
		helper.assertEntityNotPresent(EntityTypes.EYE_OF_ENDER);
		helper.assertTrue(player.overlayMessages.size() == 1 && isTranslation(player.overlayMessages.getFirst(), BLOCKED_MESSAGE),
				"expected the blocked message, got " + player.overlayMessages);
		helper.succeed();
	}

	private static boolean isTranslation(Component component, String key) {
		return component.getContents() instanceof TranslatableContents t && t.getKey().equals(key);
	}

	/** A server player without connection that records the action bar messages it receives. */
	private static class TestPlayer extends ServerPlayer {
		final List<Component> overlayMessages = new ArrayList<>();
		private final GameType gameType;

		private TestPlayer(GameTestHelper helper, GameType gameType) {
			super(helper.getLevel().getServer(), helper.getLevel(), new GameProfile(UUID.randomUUID(), "test-eye-player"), ClientInformation.createDefault());
			this.gameType = gameType;
			gameType.updatePlayerAbilities(getAbilities());
		}

		static TestPlayer holdingEyes(GameTestHelper helper, GameType gameType, int count) {
			TestPlayer player = new TestPlayer(helper, gameType);
			Vec3 pos = helper.absoluteVec(new Vec3(0.5, 1, 0.5));
			player.setPos(pos.x, pos.y, pos.z);
			player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.ENDER_EYE, count));
			return player;
		}

		@Override
		public GameType gameMode() {
			return gameType;
		}

		@Override
		public boolean isClientAuthoritative() {
			return false;
		}

		@Override
		public void sendOverlayMessage(Component message) {
			overlayMessages.add(message);
		}
	}
}
