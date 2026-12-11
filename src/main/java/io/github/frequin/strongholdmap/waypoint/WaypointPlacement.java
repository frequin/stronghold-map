package io.github.frequin.strongholdmap.waypoint;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.function.Supplier;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.Container;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.storage.loot.LootTable;

import io.github.frequin.strongholdmap.Seam;
import io.github.frequin.strongholdmap.StrongholdMap;
import io.github.frequin.strongholdmap.item.ModItems;
import io.github.frequin.strongholdmap.lootvalue.LootValueService;

/**
 * Waypoint placement: when a container generates its loot, after the vanilla loot, one draw with the chance of its
 * table. The Waypoint is never added to loot tables (see docs/adr/0002).
 */
public final class WaypointPlacement {

	/** Block containers that can receive a Waypoint. */
	public static final TagKey<Block> CONTAINERS = TagKey.create(Registries.BLOCK, StrongholdMap.id("waypoint_containers"));

	/** Container entities that can receive a Waypoint. */
	public static final TagKey<EntityType<?>> CONTAINER_ENTITIES = TagKey.create(Registries.ENTITY_TYPE, StrongholdMap.id("waypoint_container_entities"));

	/** Structures whose containers have value 0. */
	public static final TagKey<Structure> EXCLUDED_STRUCTURES = TagKey.create(Registries.STRUCTURE, StrongholdMap.id("waypoint_excluded_structures"));

	/** Tells whether a position is inside a piece of an excluded structure. */
	@FunctionalInterface
	public interface ExcludedStructureCheck {
		boolean isExcluded(ServerLevel level, BlockPos pos);
	}

	/**
	 * True if a structure of the tag {@link #EXCLUDED_STRUCTURES} has a piece at this position (any stronghold is enough,
	 * overlap does no harm).
	 */
	public static final ExcludedStructureCheck IN_EXCLUDED_STRUCTURE_PIECE =
		(level, pos) -> level.structureManager().getStructureWithPieceAt(pos, EXCLUDED_STRUCTURES).isValid();

	private static final Seam<ExcludedStructureCheck> EXCLUDED_STRUCTURE_CHECK = new Seam<>(IN_EXCLUDED_STRUCTURE_PIECE);

	/** Identifies the structure instance that has a piece at a position, if any. */
	@FunctionalInterface
	public interface StructureInstanceLookup {
		Optional<String> instanceAt(ServerLevel level, BlockPos pos);
	}

	/**
	 * The first structure instance with a piece at this position, as {@code dimension/structure/startChunkX,startChunkZ}.
	 * Overlapping structures are rare; counting the Waypoint in one of them is enough.
	 */
	public static final StructureInstanceLookup STRUCTURE_INSTANCE_AT = (level, pos) -> {
		StructureStart start = level.structureManager().getStructureWithPieceAt(pos, structure -> true);
		if (!start.isValid()) {
			return Optional.empty();
		}
		return level.registryAccess().lookupOrThrow(Registries.STRUCTURE).getResourceKey(start.getStructure())
			.map(key -> level.dimension().identifier() + "/" + key.identifier() + "/" + start.getChunkPos().x() + "," + start.getChunkPos().z());
	};

	private static final Seam<StructureInstanceLookup> STRUCTURE_INSTANCE = new Seam<>(STRUCTURE_INSTANCE_AT);

	private WaypointPlacement() {
	}

	/**
	 * Replaces the excluded structure check for the duration of {@code action}. Test seam: the gametest world
	 * has no structures.
	 */
	public static <T> T withExcludedStructureCheck(ExcludedStructureCheck replacement, Supplier<T> action) {
		return EXCLUDED_STRUCTURE_CHECK.with(replacement, action);
	}

	/**
	 * Replaces the structure instance lookup for the duration of {@code action}. Test seam: the gametest world has no
	 * structures.
	 */
	public static <T> T withStructureInstanceLookup(StructureInstanceLookup replacement, Supplier<T> action) {
		return STRUCTURE_INSTANCE.with(replacement, action);
	}

	/** Block container that just generated its vanilla loot from {@code table}. */
	public static void afterLootGenerated(BlockEntity container, ResourceKey<LootTable> table) {
		if (container.getLevel() instanceof ServerLevel level && container.getBlockState().is(CONTAINERS)) {
			afterLootGenerated((Container) container, level, container.getBlockPos(), table);
		}
	}

	/** Container entity that just generated its vanilla loot from {@code table}. */
	public static void afterLootGenerated(Entity container, ResourceKey<LootTable> table) {
		if (container.level() instanceof ServerLevel level && container.is(CONTAINER_ENTITIES)) {
			afterLootGenerated((Container) container, level, container.blockPosition(), table);
		}
	}

	private static void afterLootGenerated(Container container, ServerLevel level, BlockPos pos, ResourceKey<LootTable> table) {
		// Value 0 in the End and in excluded structures: the End is only reachable after using the map, and a Waypoint inside the stronghold is useless.
		boolean zeroValue = level.dimension() == Level.END || EXCLUDED_STRUCTURE_CHECK.get().isExcluded(level, pos);
		if (zeroValue) {
			return;
		}
		// Each Waypoint already placed in the same structure instance lowers the chance: a structure with many containers
		// (ancient city) would otherwise hand out several Waypoints.
		Optional<String> instance = STRUCTURE_INSTANCE.get().instanceAt(level, pos);
		StructureWaypoints placed = level.getServer().overworld().getDataStorage().computeIfAbsent(StructureWaypoints.TYPE);
		int alreadyPlaced = instance.map(placed::count).orElse(0);
		double chance = LootValueService.current().chance(table.identifier().toString(), alreadyPlaced);
		WaypointDraw.slot(chance, () -> emptySlots(container), level.getRandom()::nextLong).ifPresent(slot -> {
			container.setItem(slot, new ItemStack(ModItems.MAP_WAYPOINT));
			instance.ifPresent(placed::increment);
		});
	}

	/**
	 * Empty slots of the container. If there are none, frees one by merging two stacks of the same item that vanilla
	 * filling split apart (no item lost or replaced): otherwise tables with abundant loot, which vanilla spreads
	 * across all slots, would lose a good part of their chance (about 1 buried treasure chest in 3 is full).
	 */
	private static List<Integer> emptySlots(Container container) {
		List<Integer> slots = new ArrayList<>();
		for (int slot = 0; slot < container.getContainerSize(); slot++) {
			if (container.getItem(slot).isEmpty()) {
				slots.add(slot);
			}
		}
		if (slots.isEmpty()) {
			freeSlotByMerging(container).ifPresent(slots::add);
		}
		return slots;
	}

	private static OptionalInt freeSlotByMerging(Container container) {
		for (int into = 0; into < container.getContainerSize(); into++) {
			ItemStack target = container.getItem(into);
			for (int from = into + 1; from < container.getContainerSize(); from++) {
				ItemStack source = container.getItem(from);
				if (ItemStack.isSameItemSameComponents(target, source) && target.getCount() + source.getCount() <= target.getMaxStackSize()) {
					container.setItem(into, target.copyWithCount(target.getCount() + source.getCount()));
					container.setItem(from, ItemStack.EMPTY);
					return OptionalInt.of(from);
				}
			}
		}
		return OptionalInt.empty();
	}
}
