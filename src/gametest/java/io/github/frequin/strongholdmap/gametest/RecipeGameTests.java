package io.github.frequin.strongholdmap.gametest;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;

/** Eight Waypoints around an empty map give an Unlocated Map. */
public class RecipeGameTests {

	/** 3x3 grid: empty map in the centre, Waypoints in the slots whose index is in {@code waypointSlots}. */
	private static CraftingInput grid(Item waypoint, int... waypointSlots) {
		List<ItemStack> items = new ArrayList<>();
		for (int i = 0; i < 9; i++) {
			items.add(ItemStack.EMPTY);
		}
		items.set(4, new ItemStack(Items.MAP));
		for (int slot : waypointSlots) {
			items.set(slot, new ItemStack(waypoint));
		}
		return CraftingInput.of(3, 3, items);
	}

	private static Optional<RecipeHolder<CraftingRecipe>> craft(GameTestHelper helper, CraftingInput input) {
		return helper.getLevel().recipeAccess().getRecipeFor(RecipeType.CRAFTING, input, helper.getLevel());
	}

	@GameTest
	public void eightWaypointsAroundAnEmptyMapGiveAnUnlocatedMap(GameTestHelper helper) {
		Item waypoint = ItemsGameTests.item(helper, "map_waypoint");
		Item map = ItemsGameTests.item(helper, "stronghold_map");
		CraftingInput input = grid(waypoint, 0, 1, 2, 3, 5, 6, 7, 8);
		Optional<RecipeHolder<CraftingRecipe>> recipe = craft(helper, input);
		helper.assertTrue(recipe.isPresent(), "no recipe for 8 Waypoints around a map");
		helper.assertTrue("stronghold_map:stronghold_map".equals(recipe.get().id().identifier().toString()), "recipe id " + recipe.get().id());
		ItemStack result = recipe.get().value().assemble(input);
		helper.assertTrue(result.is(map) && result.getCount() == 1, "result " + result);
		helper.succeed();
	}

	@GameTest
	public void sevenWaypointsGiveNothing(GameTestHelper helper) {
		Item waypoint = ItemsGameTests.item(helper, "map_waypoint");
		Optional<RecipeHolder<CraftingRecipe>> recipe = craft(helper, grid(waypoint, 0, 1, 2, 3, 5, 6, 7));
		helper.assertTrue(recipe.isEmpty(), "7 Waypoints crafted " + recipe);
		helper.succeed();
	}

}
