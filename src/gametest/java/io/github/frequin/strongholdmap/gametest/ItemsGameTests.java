package io.github.frequin.strongholdmap.gametest;

import java.util.List;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;

import io.github.frequin.strongholdmap.StrongholdMap;

/** The Waypoint and the Unlocated Map exist, with their stack size and rarity. */
public class ItemsGameTests {

	static Item item(GameTestHelper helper, String path) {
		Identifier id = StrongholdMap.id(path);
		helper.assertTrue(BuiltInRegistries.ITEM.containsKey(id), id + " is not registered");
		return BuiltInRegistries.ITEM.getValue(id);
	}

	@GameTest
	public void waypointStacksBy16AndIsUncommon(GameTestHelper helper) {
		ItemStack stack = new ItemStack(item(helper, "map_waypoint"));
		helper.assertTrue(stack.getMaxStackSize() == 16, "Waypoint stacks by " + stack.getMaxStackSize());
		helper.assertTrue(stack.get(DataComponents.RARITY) == Rarity.UNCOMMON, "Waypoint rarity " + stack.get(DataComponents.RARITY));
		helper.succeed();
	}

	@GameTest
	public void unlocatedMapStacksBy1AndIsUncommon(GameTestHelper helper) {
		ItemStack stack = new ItemStack(item(helper, "stronghold_map"));
		helper.assertTrue(stack.getMaxStackSize() == 1, "Map stacks by " + stack.getMaxStackSize());
		helper.assertTrue(stack.get(DataComponents.RARITY) == Rarity.UNCOMMON, "Map rarity " + stack.get(DataComponents.RARITY));
		helper.succeed();
	}

	@GameTest
	public void waypointHasItsTooltip(GameTestHelper helper) {
		assertTooltip(helper, "map_waypoint");
		helper.succeed();
	}

	@GameTest
	public void unlocatedMapHasItsTooltip(GameTestHelper helper) {
		assertTooltip(helper, "stronghold_map");
		helper.succeed();
	}

	@GameTest
	public void waypointIsInTheIngredientsTab(GameTestHelper helper) {
		assertInTab(helper, "map_waypoint", CreativeModeTabs.INGREDIENTS);
		helper.succeed();
	}

	@GameTest
	public void unlocatedMapIsInTheToolsAndUtilitiesTab(GameTestHelper helper) {
		assertInTab(helper, "stronghold_map", CreativeModeTabs.TOOLS_AND_UTILITIES);
		helper.succeed();
	}

	private static void assertInTab(GameTestHelper helper, String path, ResourceKey<CreativeModeTab> key) {
		CreativeModeTab tab = BuiltInRegistries.CREATIVE_MODE_TAB.getValueOrThrow(key);
		tab.buildContents(new CreativeModeTab.ItemDisplayParameters(helper.getLevel().enabledFeatures(), false, helper.getLevel().registryAccess()));
		helper.assertTrue(tab.contains(new ItemStack(item(helper, path))), path + " is not in tab " + key.identifier());
	}

	private static void assertTooltip(GameTestHelper helper, String path) {
		String key = "item.stronghold_map." + path + ".tooltip";
		List<Component> lines = new ItemStack(item(helper, path)).getTooltipLines(Item.TooltipContext.EMPTY, null, TooltipFlag.NORMAL);
		boolean found = lines.stream().anyMatch(line -> line.getContents() instanceof TranslatableContents t && t.getKey().equals(key));
		helper.assertTrue(found, path + " tooltip lacks " + key + ": " + lines);
	}

}
