package io.github.frequin.strongholdmap.gametest;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.mojang.authlib.GameProfile;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.inventory.CartographyTableMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.MapItem;
import net.minecraft.world.item.component.MapDecorations;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.levelgen.structure.BuiltinStructures;
import net.minecraft.world.level.saveddata.maps.MapDecoration;
import net.minecraft.world.level.saveddata.maps.MapDecorationTypes;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;
import net.minecraft.world.phys.Vec3;

import io.github.frequin.strongholdmap.map.StrongholdMapLocation;

/** Locating the Stronghold Map on its first use. */
public class StrongholdMapGameTests {

	private static final String LOCATED_NAME = "item.stronghold_map.stronghold_map.filled";
	private static final String NO_STRONGHOLD_MESSAGE = "stronghold_map.map_finds_no_stronghold";

	@GameTest
	public void usingTheMapInTheOverworldGivesANamedFilledMapWithAnEyeMarkerOnTheStronghold(GameTestHelper helper) {
		TestPlayer player = TestPlayer.holdingUnlocatedMap(helper);
		BlockPos stronghold = player.blockPosition().offset(700, 0, -300);

		InteractionResult result = StrongholdMapLocation.withLocator((level, origin) -> stronghold, player::useHeldItem);

		helper.assertTrue(result instanceof InteractionResult.Success, "expected SUCCESS, got " + result);
		ItemStack map = player.getMainHandItem();
		helper.assertTrue(map.is(Items.FILLED_MAP) && map.getCount() == 1, "hand holds " + map);
		helper.assertTrue(isTranslation(map.get(DataComponents.ITEM_NAME), LOCATED_NAME), "map name " + map.get(DataComponents.ITEM_NAME));
		MapDecorations decorations = map.get(DataComponents.MAP_DECORATIONS);
		helper.assertTrue(decorations != null && decorations.decorations().size() == 1, "decorations " + decorations);
		MapDecorations.Entry marker = decorations.decorations().values().iterator().next();
		helper.assertTrue(marker.type().is(StrongholdMapLocation.STRONGHOLD_DECORATION_ID), "marker type " + marker.type());
		helper.assertTrue(marker.x() == stronghold.getX() && marker.z() == stronghold.getZ(), "marker at " + marker.x() + ", " + marker.z());
		helper.succeed();
	}

	@GameTest
	public void theLocatedMapUsesTheExplorerZoomAroundTheStrongholdAndShowsAFarPlayerOnItsEdge(GameTestHelper helper) {
		TestPlayer player = TestPlayer.holdingUnlocatedMap(helper);
		BlockPos stronghold = player.blockPosition().offset(-5000, 0, 4000);

		StrongholdMapLocation.withLocator((level, origin) -> stronghold, player::useHeldItem);

		ItemStack map = player.getMainHandItem();
		MapItemSavedData data = MapItem.getSavedData(map, helper.getLevel());
		helper.assertTrue(data != null, "the located map has no map data");
		helper.assertTrue(data.scale == 2, "map scale " + data.scale);
		int halfWidth = 64 << data.scale;
		helper.assertTrue(Math.abs(stronghold.getX() - data.centerX) < halfWidth && Math.abs(stronghold.getZ() - data.centerZ) < halfWidth,
				"stronghold " + stronghold + " outside the map centred on " + data.centerX + ", " + data.centerZ);
		data.tickCarriedBy(player, map, null);
		boolean onEdge = false;
		for (MapDecoration decoration : data.getDecorations()) {
			onEdge |= decoration.type().is(MapDecorationTypes.PLAYER_OFF_LIMITS);
		}
		helper.assertTrue(onEdge, "the far player is not shown on the map edge: " + data.getDecorations());
		helper.succeed();
	}

	@GameTest
	public void theStrongholdIsSearchedFromThePlayerPosition(GameTestHelper helper) {
		TestPlayer player = TestPlayer.holdingUnlocatedMap(helper);
		List<BlockPos> origins = new ArrayList<>();

		StrongholdMapLocation.withLocator((level, origin) -> {
			origins.add(origin);
			return origin.offset(100, 0, 100);
		}, player::useHeldItem);

		helper.assertTrue(origins.equals(List.of(player.blockPosition())), "searched from " + origins + ", player at " + player.blockPosition());
		helper.succeed();
	}

	@GameTest
	public void inTheOverworldWithoutAStrongholdTheMapStaysUnlocatedAndSaysSo(GameTestHelper helper) {
		// Production locator: the gametest world generates no structures, as with an empty Target strongholds tag.
		assertStaysUnlocated(helper, TestPlayer.holdingUnlocatedMap(helper));
	}

	@GameTest(dimension = "minecraft:the_nether")
	public void inTheNetherTheMapStaysUnlocatedAndSaysSo(GameTestHelper helper) {
		TestPlayer player = TestPlayer.holdingUnlocatedMap(helper);
		StrongholdMapLocation.withLocator((level, origin) -> origin, () -> {
			assertStaysUnlocated(helper, player);
			return null;
		});
	}

	@GameTest
	public void strongholdIsATargetStronghold(GameTestHelper helper) {
		boolean targeted = helper.getLevel().registryAccess().lookupOrThrow(Registries.STRUCTURE).getOrThrow(BuiltinStructures.STRONGHOLD)
				.is(StrongholdMapLocation.TARGET_STRONGHOLDS);
		helper.assertTrue(targeted, "minecraft:stronghold is not in #stronghold_map:target_strongholds");
		helper.succeed();
	}

	@GameTest
	public void theCartographyTableCopiesTheNameAndTheMarker(GameTestHelper helper) {
		TestPlayer player = TestPlayer.holdingUnlocatedMap(helper);
		ItemStack located = locate(player, player.blockPosition().offset(300, 0, 300));
		CartographyTableMenu menu = new CartographyTableMenu(0, player.getInventory(), ContainerLevelAccess.create(helper.getLevel(), helper.absolutePos(BlockPos.ZERO)));

		menu.getSlot(0).set(located.copy());
		menu.getSlot(1).set(new ItemStack(Items.MAP));

		assertSameLocatedMap(helper, located, menu.getSlot(2).getItem(), 2);
	}

	@GameTest
	public void theCloningRecipeCopiesTheNameAndTheMarker(GameTestHelper helper) {
		TestPlayer player = TestPlayer.holdingUnlocatedMap(helper);
		ItemStack located = locate(player, player.blockPosition().offset(-300, 0, 300));
		CraftingInput input = CraftingInput.of(2, 1, List.of(located.copy(), new ItemStack(Items.MAP)));

		Optional<RecipeHolder<CraftingRecipe>> recipe = helper.getLevel().recipeAccess().getRecipeFor(RecipeType.CRAFTING, input, helper.getLevel());

		helper.assertTrue(recipe.isPresent(), "no cloning recipe for a located map");
		assertSameLocatedMap(helper, located, recipe.get().value().assemble(input), 2);
	}

	private static ItemStack locate(TestPlayer player, BlockPos stronghold) {
		StrongholdMapLocation.withLocator((level, origin) -> stronghold, player::useHeldItem);
		return player.getMainHandItem();
	}

	private static void assertSameLocatedMap(GameTestHelper helper, ItemStack original, ItemStack copy, int count) {
		helper.assertTrue(copy.is(Items.FILLED_MAP) && copy.getCount() == count, "copy " + copy);
		helper.assertTrue(isTranslation(copy.get(DataComponents.ITEM_NAME), LOCATED_NAME), "copy name " + copy.get(DataComponents.ITEM_NAME));
		helper.assertTrue(original.get(DataComponents.MAP_DECORATIONS).equals(copy.get(DataComponents.MAP_DECORATIONS)), "copy marker " + copy.get(DataComponents.MAP_DECORATIONS));
		helper.assertTrue(original.get(DataComponents.MAP_ID).equals(copy.get(DataComponents.MAP_ID)), "copy map id " + copy.get(DataComponents.MAP_ID));
		helper.succeed();
	}

	private static void assertStaysUnlocated(GameTestHelper helper, TestPlayer player) {
		InteractionResult result = player.useHeldItem();

		helper.assertTrue(result instanceof InteractionResult.Fail, "expected FAIL, got " + result);
		ItemStack held = player.getMainHandItem();
		helper.assertTrue(held.is(ItemsGameTests.item(helper, "stronghold_map")) && held.getCount() == 1 && held.getComponentsPatch().isEmpty(),
				"the unlocated map should stay as it was, hand holds " + held);
		helper.assertTrue(player.overlayMessages.size() == 1 && isTranslation(player.overlayMessages.getFirst(), NO_STRONGHOLD_MESSAGE),
				"expected the no-stronghold message, got " + player.overlayMessages);
		helper.succeed();
	}

	static boolean isTranslation(Component component, String key) {
		return component != null && component.getContents() instanceof TranslatableContents t && t.getKey().equals(key);
	}

	/** A server player without connection that records the action bar messages it receives. */
	static class TestPlayer extends ServerPlayer {
		final List<Component> overlayMessages = new ArrayList<>();

		private TestPlayer(GameTestHelper helper) {
			super(helper.getLevel().getServer(), helper.getLevel(), new GameProfile(UUID.randomUUID(), "test-map-player"), ClientInformation.createDefault());
			GameType.SURVIVAL.updatePlayerAbilities(getAbilities());
		}

		static TestPlayer holdingUnlocatedMap(GameTestHelper helper) {
			TestPlayer player = new TestPlayer(helper);
			Vec3 pos = helper.absoluteVec(new Vec3(0.5, 1, 0.5));
			player.setPos(pos.x, pos.y, pos.z);
			player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ItemsGameTests.item(helper, "stronghold_map")));
			return player;
		}

		InteractionResult useHeldItem() {
			return gameMode.useItem(this, level(), getMainHandItem(), InteractionHand.MAIN_HAND);
		}

		@Override
		public GameType gameMode() {
			return GameType.SURVIVAL;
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
