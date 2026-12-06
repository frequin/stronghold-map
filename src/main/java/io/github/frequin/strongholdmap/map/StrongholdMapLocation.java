package io.github.frequin.strongholdmap.map;

import java.util.function.Supplier;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.MapItem;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.saveddata.maps.MapDecorationType;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;

import io.github.frequin.strongholdmap.Seam;
import io.github.frequin.strongholdmap.StrongholdMap;

/**
 * Locating the Unlocated Map: on its first use in the Overworld, it becomes a vanilla filled map
 * named "Stronghold Map", centred on the nearest Target Stronghold.
 */
public final class StrongholdMapLocation {

	/** Target Strongholds of the Stronghold Map. */
	public static final TagKey<Structure> TARGET_STRONGHOLDS = TagKey.create(Registries.STRUCTURE, StrongholdMap.id("target_strongholds"));

	public static final ResourceKey<MapDecorationType> STRONGHOLD_DECORATION_ID = ResourceKey.create(Registries.MAP_DECORATION_TYPE, StrongholdMap.id("stronghold"));

	/** Marqueur en œil de l'Ender ; sprite {@code assets/stronghold_map/textures/map/decorations/stronghold.png}. */
	public static final Holder<MapDecorationType> STRONGHOLD_DECORATION = Registry.registerForHolder(BuiltInRegistries.MAP_DECORATION_TYPE,
		STRONGHOLD_DECORATION_ID, new MapDecorationType(StrongholdMap.id("stronghold"), true, false));

	/** Name key of the located map. */
	public static final String LOCATED_NAME = "item.stronghold_map.stronghold_map.filled";

	/** Action bar message outside the Overworld or when no Target Stronghold is found. */
	public static final String NO_STRONGHOLD_MESSAGE = "stronghold_map.map_finds_no_stronghold";

	/** Explorer map zoom ({@code ExplorationMapFunction.DEFAULT_ZOOM}). */
	private static final byte EXPLORER_MAP_SCALE = 2;

	/** Rayon de recherche en chunks, comme l'œil de l'Ender vanilla. */
	private static final int SEARCH_RADIUS = 100;

	/**
	 * Nearest Target Stronghold, without skipping strongholds already shown ({@code createReference = false}): two maps
	 * located at the same spot show the same stronghold. Vanilla strongholds are on concentric rings, found without a scan.
	 */
	public static final StrongholdLocator NEAREST_TARGET_STRONGHOLD =
		(level, origin) -> level.findNearestMapStructure(TARGET_STRONGHOLDS, origin, SEARCH_RADIUS, false);

	private static final Seam<StrongholdLocator> LOCATOR = new Seam<>(NEAREST_TARGET_STRONGHOLD);

	private StrongholdMapLocation() {
	}

	/**
	 * Registers the decoration type {@link #STRONGHOLD_DECORATION}: the call forces the class to load, and its
	 * static initialisation does the registration. Call once at mod initialisation.
	 */
	public static void registerDecorationType() {
	}

	/** Replaces the locator for the duration of {@code action}. Test seam: the gametest world has no structures. */
	public static <T> T withLocator(StrongholdLocator replacement, Supplier<T> action) {
		return LOCATOR.with(replacement, action);
	}

	/** Use of the Unlocated Map in hand; only the server decides. */
	static InteractionResult use(Level level, Player player, InteractionHand hand) {
		if (!(level instanceof ServerLevel serverLevel)) {
			return InteractionResult.SUCCESS;
		}
		BlockPos stronghold = level.dimension() == Level.OVERWORLD ? LOCATOR.get().locate(serverLevel, player.blockPosition()) : null;
		if (stronghold == null) {
			player.sendOverlayMessage(Component.translatable(NO_STRONGHOLD_MESSAGE));
			return InteractionResult.FAIL;
		}
		ItemStack map = MapItem.create(serverLevel, stronghold.getX(), stronghold.getZ(), EXPLORER_MAP_SCALE, true, true);
		MapItem.renderBiomePreviewMap(serverLevel, map);
		MapItemSavedData.addTargetDecoration(map, stronghold, "+", STRONGHOLD_DECORATION);
		map.set(DataComponents.ITEM_NAME, Component.translatable(LOCATED_NAME));
		serverLevel.playSound(null, player, SoundEvents.UI_CARTOGRAPHY_TABLE_TAKE_RESULT, player.getSoundSource(), 1.0F, 1.0F);
		return InteractionResult.SUCCESS.heldItemTransformedTo(map);
	}

}
