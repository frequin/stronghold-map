package io.github.frequin.strongholdmap.item;

import java.util.function.Function;

import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;

import io.github.frequin.strongholdmap.StrongholdMap;

/** The mod's items: the Waypoint and the Unlocated Map. */
public final class ModItems {

	/** Waypoint. The stack size of 16 is fixed in code, not configurable. */
	public static final Item MAP_WAYPOINT = register("map_waypoint", TooltipItem::new,
		new Item.Properties().stacksTo(16).rarity(Rarity.UNCOMMON));

	/** Unlocated Map. */
	public static final Item STRONGHOLD_MAP = register("stronghold_map", io.github.frequin.strongholdmap.map.StrongholdMapItem::new,
		new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON));

	private ModItems() {
	}

	/** Registers the items (class loading) and adds them to the creative tabs. */
	public static void init() {
		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.INGREDIENTS).register(output -> output.accept(MAP_WAYPOINT));
		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.TOOLS_AND_UTILITIES).register(output -> output.insertAfter(Items.MAP, STRONGHOLD_MAP));
	}

	private static Item register(String path, Function<Item.Properties, Item> factory, Item.Properties properties) {
		Identifier id = StrongholdMap.id(path);
		Item item = factory.apply(properties.setId(ResourceKey.create(Registries.ITEM, id)));
		return Registry.register(BuiltInRegistries.ITEM, id, item);
	}

}
